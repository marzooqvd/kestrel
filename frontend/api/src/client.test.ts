import { describe, expect, it, vi } from 'vitest';
import { ApiError, createApiClient, isUnreachable } from './client';
import type { User } from './types';

const user: User = {
	id: 'u1',
	firstName: 'Ada',
	lastName: 'Lovelace',
	email: 'ada@shop.test',
	role: 'CUSTOMER',
	avatarUrl: null,
	active: true,
	createdAt: '2026-01-01T00:00:00Z'
};

const json = (status: number, body: unknown) =>
	new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

const unauthorized = () =>
	json(401, { status: 401, title: 'Unauthorized', detail: 'Token expired', code: 2001, timestamp: '' });

const serverDown = () =>
	json(503, { status: 503, title: 'Service Unavailable', detail: 'Try again later', code: 1000, timestamp: '' });

/** A fake backend: protected routes accept only the current access token, refresh rotates it. */
function fakeBackend({ refresh = 'rotate' as 'rotate' | Response | Error } = {}) {
	const state = { token: null as string | null, issued: 0 };
	const requests: { path: string; auth: string | null }[] = [];
	const issue = () => {
		state.token = `t${++state.issued}`;
		return json(200, { accessToken: state.token, expiresIn: 900, user });
	};
	const fetch = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
		const path = new URL(String(input), 'http://x').pathname.replace(/^\/api/, '');
		const auth = new Headers(init?.headers).get('Authorization');
		requests.push({ path, auth });
		await new Promise((r) => setTimeout(r, 5));
		if (path === '/auth/login') return issue();
		if (path === '/auth/refresh') {
			if (refresh === 'rotate') return issue();
			if (refresh instanceof Error) throw refresh;
			return refresh;
		}
		if (!state.token || auth !== `Bearer ${state.token}`) return unauthorized();
		return json(200, { path });
	});
	return { state, requests, fetch, refreshCalls: () => requests.filter((r) => r.path === '/auth/refresh').length };
}

async function signedInClient(backend: ReturnType<typeof fakeBackend>) {
	const api = createApiClient({ baseUrl: '/api', fetch: backend.fetch });
	await api.login({ email: user.email, password: 'secret123' });
	backend.state.token = 'expired-on-server';
	return api;
}

describe('createApiClient token refresh', () => {
	it('shares one refresh between concurrent 401s', async () => {
		const backend = fakeBackend();
		const api = await signedInClient(backend);

		const results = await Promise.all([api.cart.get(), api.wishlist.list(), api.orders.list()]);

		expect(backend.refreshCalls()).toBe(1);
		expect(results).toEqual([{ path: '/cart' }, { path: '/wishlist' }, { path: '/orders' }]);
	});

	it('retries the original request with the refreshed token', async () => {
		const backend = fakeBackend();
		const api = await signedInClient(backend);

		await expect(api.me.get()).resolves.toEqual({ path: '/me' });

		const meRequests = backend.requests.filter((r) => r.path === '/me').map((r) => r.auth);
		expect(meRequests).toEqual(['Bearer t1', 'Bearer t2']);
	});

	it('clears the session and notifies listeners when the refresh answers 401', async () => {
		const backend = fakeBackend({ refresh: unauthorized() });
		const api = await signedInClient(backend);
		const listener = vi.fn();
		api.onAuthChange(listener);

		const error = await api.cart.get().catch((e: unknown) => e);

		expect(error).toBeInstanceOf(ApiError);
		expect((error as ApiError).status).toBe(401);
		expect(listener).toHaveBeenCalledExactlyOnceWith(null);
		expect(api.getUser()).toBeNull();
		await api.cart.get().catch(() => {});
		expect(backend.requests.at(-2)).toEqual({ path: '/cart', auth: null });
	});

	it('keeps the session and rejects with the server error when the refresh answers 5xx', async () => {
		const backend = fakeBackend({ refresh: serverDown() });
		const api = await signedInClient(backend);
		const listener = vi.fn();
		api.onAuthChange(listener);

		const error = await api.cart.get().catch((e: unknown) => e);

		expect(error).toBeInstanceOf(ApiError);
		expect((error as ApiError).status).toBe(503);
		expect(listener).not.toHaveBeenCalled();
		expect(api.getUser()).toEqual(user);
	});

	it('keeps the session and rejects with the network error when the refresh cannot reach the API', async () => {
		const offline = new TypeError('Failed to fetch');
		const backend = fakeBackend({ refresh: offline });
		const api = await signedInClient(backend);

		await expect(api.cart.get()).rejects.toBe(offline);
		expect(api.getUser()).toEqual(user);
	});

	it('does not refresh when the login itself is rejected', async () => {
		const fetch = vi.fn(async () => unauthorized());
		const api = createApiClient({ baseUrl: '/api', fetch });

		await expect(api.login({ email: 'x@y.z', password: 'nope' })).rejects.toBeInstanceOf(ApiError);
		expect(fetch).toHaveBeenCalledTimes(1);
	});
});

describe('restoreSession', () => {
	it('resolves null for a guest, whose refresh answers 204', async () => {
		const backend = fakeBackend({ refresh: new Response(null, { status: 204 }) });
		const api = createApiClient({ baseUrl: '/api', fetch: backend.fetch });

		await expect(api.restoreSession()).resolves.toBeNull();
		expect(api.getUser()).toBeNull();
	});

	it('resolves the user when the refresh cookie is valid', async () => {
		const api = createApiClient({ baseUrl: '/api', fetch: fakeBackend().fetch });

		await expect(api.restoreSession()).resolves.toEqual(user);
	});

	it('rejects with the server error when the API is down', async () => {
		const api = createApiClient({ baseUrl: '/api', fetch: fakeBackend({ refresh: serverDown() }).fetch });

		const error = await api.restoreSession().catch((e: unknown) => e);

		expect(error).toBeInstanceOf(ApiError);
		expect((error as ApiError).status).toBe(503);
	});
});

describe('logout', () => {
	it('clears the session once the server has revoked the refresh cookie', async () => {
		const fetch = vi.fn(async (input: RequestInfo | URL) =>
			String(input).endsWith('/auth/logout') ? new Response(null, { status: 204 }) : json(200, { accessToken: 't1', expiresIn: 900, user })
		);
		const api = createApiClient({ baseUrl: '/api', fetch });
		await api.login({ email: user.email, password: 'secret123' });

		await api.logout();

		expect(api.getUser()).toBeNull();
	});

	it('stays signed in and rejects when the server logout fails', async () => {
		const fetch = vi.fn(async (input: RequestInfo | URL) =>
			String(input).endsWith('/auth/logout') ? serverDown() : json(200, { accessToken: 't1', expiresIn: 900, user })
		);
		const api = createApiClient({ baseUrl: '/api', fetch });
		await api.login({ email: user.email, password: 'secret123' });

		await expect(api.logout()).rejects.toBeInstanceOf(ApiError);
		expect(api.getUser()).toEqual(user);
	});
});

describe('refresh across tabs', () => {
	/** One browser cookie jar shared by tabs, and a backend that rotates the refresh cookie and revokes the login on reuse. */
	function rotatingBackend() {
		const jar = { cookie: 'c0', valid: 'c0', revoked: false, rotations: 0 };
		const fetch = vi.fn(async (input: RequestInfo | URL) => {
			const sent = jar.cookie;
			await new Promise((r) => setTimeout(r, 5));
			if (!String(input).endsWith('/auth/refresh')) return unauthorized();
			if (jar.revoked || sent !== jar.valid) {
				jar.revoked = true;
				return unauthorized();
			}
			jar.valid = jar.cookie = `c${++jar.rotations}`;
			return json(200, { accessToken: `t${jar.rotations}`, expiresIn: 900, user });
		});
		return { jar, fetch };
	}

	it('two tabs restoring at once both stay signed in', async () => {
		const backend = rotatingBackend();
		const tab = () => createApiClient({ baseUrl: '/api', fetch: backend.fetch });
		const [a, b] = await Promise.all([tab().restoreSession(), tab().restoreSession()]);
		expect(a?.id).toBe(user.id);
		expect(b?.id).toBe(user.id);
		expect(backend.jar.revoked).toBe(false);
		expect(backend.jar.rotations).toBe(2);
	});
});

describe('isUnreachable', () => {
	const problem = (status: number) => ({ status, title: '', detail: '', code: 0, timestamp: '' });

	it('is true for network failures and server errors only', () => {
		expect(isUnreachable(new TypeError('Failed to fetch'))).toBe(true);
		expect(isUnreachable(new ApiError(problem(503)))).toBe(true);
		expect(isUnreachable(new ApiError(problem(404)))).toBe(false);
		expect(isUnreachable(new RangeError('bug'))).toBe(false);
	});
});
