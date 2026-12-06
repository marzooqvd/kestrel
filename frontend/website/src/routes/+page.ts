import { api } from '#lib/api.ts';

export function load() {
	return { arrivals: api.catalog.products({ sort: 'newest', size: 8 }).then((page) => page.content) };
}
