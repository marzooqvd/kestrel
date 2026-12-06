import { error } from '@sveltejs/kit';
import { api, isNotFound } from '#lib/api.ts';

export async function load({ params }) {
	try {
		// 12 is the most a related block shows; each block trims to its own limit.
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
