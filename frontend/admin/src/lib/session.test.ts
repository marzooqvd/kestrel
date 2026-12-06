import { afterEach, describe, expect, it, vi } from 'vitest';
import { isHttpError } from '@sveltejs/kit';
import type { Role } from '@shop/api';
import { restoreSession, session, signIn } from './session.svelte.ts';

function stubApi(role: Role) {
	const calls: string[] = [];
	vi.stubGlobal('fetch', async (input: string, init: RequestInit) => {
		calls.push(`${init.method} ${input}`);
		if (input.endsWith('/auth/logout')) return new Response(null, { status: 204 });
		const user = { id: 'u1', firstName: 'C', lastName: 'D', email: 'c@shop.test', role, avatarUrl: null, active: true, createdAt: '' };
		return Response.json({ accessToken: 'token', expiresIn: 900, user });
	});
	return calls;
}

afterEach(() => vi.unstubAllGlobals());

describe('signIn', () => {
	it('signs a customer straight back out and keeps the session empty', async () => {
		const calls = stubApi('CUSTOMER');
		expect(await signIn('c@shop.test', 'pw')).toBe('forbidden');
		expect(calls).toEqual(['POST /admin-api/auth/login', 'POST /admin-api/auth/logout']);
		expect(session.user).toBeNull();
	});

	it('keeps a manager signed in', async () => {
		const calls = stubApi('MANAGER');
		expect(await signIn('m@shop.test', 'pw')).toBe('ok');
		expect(calls).toEqual(['POST /admin-api/auth/login']);
		expect(session.user?.role).toBe('MANAGER');
	});
});

describe('restoreSession', () => {
	it('restores a guest as signed out', async () => {
		vi.stubGlobal('fetch', async () => new Response(null, { status: 204 }));
		await expect(restoreSession()).resolves.toBeUndefined();
		expect(session.user).toBeNull();
	});

	it('fails with a can’t-reach-the-store error instead of signing out when the API is down', async () => {
		vi.stubGlobal('fetch', async () => {
			throw new TypeError('Failed to fetch');
		});
		const error = await restoreSession().catch((e: unknown) => e);
		expect(isHttpError(error, 503)).toBe(true);
		expect(isHttpError(error) && error.body.message).toMatch(/can’t reach the store/i);
	});
});
