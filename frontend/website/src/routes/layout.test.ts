import { afterEach, describe, expect, it, vi } from 'vitest';
import { isHttpError } from '@sveltejs/kit';
import { load } from './+layout.ts';

const categories = [{ id: 'c1', name: 'Kitchen', slug: 'kitchen', children: [] }];

function stubApi(refresh: () => Response) {
	vi.stubGlobal('fetch', async (input: string) => (input.endsWith('/auth/refresh') ? refresh() : Response.json(categories)));
}

afterEach(() => vi.unstubAllGlobals());

describe('the root load', () => {
	it('loads the categories for a guest', async () => {
		stubApi(() => new Response(null, { status: 204 }));
		await expect(load()).resolves.toEqual({ categories });
	});

	it('fails with a can’t-reach-the-store error instead of browsing as a guest when the API is down', async () => {
		stubApi(() => Response.json({ status: 503, title: 'Service Unavailable' }, { status: 503 }));
		const error = await load().catch((e: unknown) => e);
		expect(isHttpError(error, 503)).toBe(true);
		expect(isHttpError(error) && error.body.message).toMatch(/can’t reach the store/i);
	});
});
