import { error } from '@sveltejs/kit';
import { api, isNotFound } from '#lib/api.ts';

export async function load({ params, parent }) {
	await parent();
	try {
		return { order: await api.orders.get(params.id) };
	} catch (e) {
		if (isNotFound(e)) error(404, 'We couldn’t find that order.');
		throw e;
	}
}
