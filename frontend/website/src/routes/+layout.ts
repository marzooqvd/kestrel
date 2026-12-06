import { error } from '@sveltejs/kit';
import { isUnreachable } from '@shop/api';
import { api } from '#lib/state.svelte.ts';

export const ssr = false;

export async function load() {
	try {
		const [categories] = await Promise.all([api.catalog.categories(), api.restoreSession()]);
		return { categories };
	} catch (e) {
		if (!isUnreachable(e)) throw e;
		error(503, 'We can’t reach the store right now. Check your connection and try again.');
	}
}
