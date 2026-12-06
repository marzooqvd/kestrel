import { api } from '#lib/api.ts';

export function load() {
	// Not awaited: the page renders at once and shows skeletons until the products arrive.
	return { arrivals: api.catalog.products({ sort: 'newest', size: 8 }).then((page) => page.content) };
}
