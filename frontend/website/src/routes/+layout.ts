import { error } from '@sveltejs/kit';
import { api } from '#lib/state.svelte.ts';

export const ssr = false;

export async function load() {
	try {
		const [categories] = await Promise.all([api.catalog.categories(), api.restoreSession()]);
		return { categories };
	} catch {
		error(503, 'We can’t reach the store right now. Check your connection and try again.');
	}
}
