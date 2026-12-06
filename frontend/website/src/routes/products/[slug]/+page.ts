import { error } from '@sveltejs/kit';
import { api, isNotFound } from '#lib/api.ts';

export async function load({ params }) {
	try {
		const [product, related] = await Promise.all([
			api.catalog.product(params.slug),
			api.catalog.related(params.slug, 12).catch(() => [])
		]);
		return { product, related };
	} catch (e) {
		if (isNotFound(e)) error(404, 'This product isn’t available any more.');
		throw e;
	}
}
