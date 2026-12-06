import { api } from '#lib/state.svelte.ts';

export const ssr = false;

export async function load() {
	const [categories] = await Promise.all([
		api.catalog.categories().catch(() => []),
		// Null when signed out or the API is down; the shop still browses either way.
		api.restoreSession().catch(() => null)
	]);
	return { categories };
}
