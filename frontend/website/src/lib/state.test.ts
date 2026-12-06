import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { toast } from '@shop/ui';
import { goto } from '$app/navigation';
import { api, logout, session } from './state.svelte.ts';

vi.mock('$app/navigation', () => ({ goto: vi.fn() }));

const user = { id: 'u1', firstName: 'Ada', lastName: 'L', email: 'ada@shop.test', role: 'CUSTOMER', avatarUrl: null, active: true, createdAt: '' };
const emptyCart = { items: [], subtotalCents: 0, currency: 'usd', itemCount: 0 };

function stubApi(logoutResponse: () => Response) {
	vi.stubGlobal('fetch', async (input: string) => {
		if (input.endsWith('/auth/logout')) return logoutResponse();
		if (input.endsWith('/auth/login')) return Response.json({ accessToken: 't1', expiresIn: 900, user });
		if (input.endsWith('/wishlist')) return Response.json([]);
		return Response.json(emptyCart);
	});
}

beforeEach(() => vi.spyOn(toast, 'error'));
afterEach(() => {
	vi.unstubAllGlobals();
	vi.restoreAllMocks();
	vi.mocked(goto).mockClear();
});

describe('signing out of the website', () => {
	it('goes home signed out once the server has revoked the session', async () => {
		stubApi(() => new Response(null, { status: 204 }));
		await api.login({ email: user.email, password: 'pw' });

		await logout();

		expect(session.user).toBeNull();
		expect(goto).toHaveBeenCalledWith('/');
	});

	it('stays signed in and says so when the server logout fails', async () => {
		stubApi(() => Response.json({ status: 503, title: 'Service Unavailable', detail: 'Try again later' }, { status: 503 }));
		await api.login({ email: user.email, password: 'pw' });

		await logout();

		expect(session.user?.id).toBe(user.id);
		expect(toast.error).toHaveBeenCalledWith('Could not sign out', 'Try again later');
		expect(goto).not.toHaveBeenCalled();
	});
});
