import { error } from '@sveltejs/kit';
import { api } from '#lib/api.ts';
import { parseFilters, toProductQuery } from '#lib/filters.ts';

export async function load({ params, url, parent }) {
	const { categories } = await parent();
	const category = categories.find((c) => c.slug === params.category) ?? null;
	const subcategory = category?.children.find((c) => c.slug === params.subcategory) ?? null;
	if ((params.category && !category) || (params.subcategory && !subcategory)) error(404, 'We couldn’t find that category.');

	const filters = parseFilters(params, url.searchParams);
	// Not awaited, so a filter change shows skeletons at once instead of holding the old page.
	return { filters, category, subcategory, products: api.catalog.products(toProductQuery(filters)) };
}
