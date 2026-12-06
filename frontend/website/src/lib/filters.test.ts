import { describe, expect, it } from 'vitest';
import { filtersHref, parseFilters, toProductQuery, withFilters, type CatalogFilters } from './filters';

/** Reads a href back the way the catalog route does: params from the path, the rest from the query. */
function fromHref(href: string): CatalogFilters {
	const url = new URL(href, 'http://shop.test');
	const [, , category, subcategory] = url.pathname.split('/').map(decodeURIComponent);
	return parseFilters({ category, subcategory }, url.searchParams);
}

const defaults: CatalogFilters = {
	category: null,
	subcategory: null,
	q: '',
	minPrice: null,
	maxPrice: null,
	inStock: false,
	sort: 'newest',
	page: 0
};

describe('catalog filters and the URL', () => {
	it('round-trips every filter', () => {
		const filters: CatalogFilters = {
			category: 'kitchen',
			subcategory: 'serveware',
			q: 'stone mug',
			minPrice: 20,
			maxPrice: 80.5,
			inStock: true,
			sort: 'price_desc',
			page: 2
		};
		const href = filtersHref(filters);
		expect(href).toBe('/shop/kitchen/serveware?q=stone+mug&min=20&max=80.5&inStock=1&sort=price_desc&page=3');
		expect(fromHref(href)).toEqual(filters);
	});

	it('keeps defaults out of the URL', () => {
		expect(filtersHref(defaults)).toBe('/shop');
		expect(filtersHref({ ...defaults, category: 'kitchen' })).toBe('/shop/kitchen');
		expect(fromHref('/shop')).toEqual(defaults);
	});

	it('falls back to defaults for values it does not understand', () => {
		expect(fromHref('/shop?sort=cheapest&page=zero&min=-5&max=abc&inStock=yes')).toEqual(defaults);
		expect(fromHref('/shop?page=1').page).toBe(0);
	});

	it('starts from the first page when a filter changes, but not when paging', () => {
		const onPage3 = { ...defaults, category: 'kitchen', page: 2 };
		expect(withFilters(onPage3, { inStock: true }).page).toBe(0);
		expect(withFilters(onPage3, { page: 3 }).page).toBe(3);
	});

	it('asks the API for prices in cents and only the filters that are set', () => {
		expect(toProductQuery({ ...defaults, category: 'kitchen', minPrice: 19.99, page: 1 })).toEqual({
			category: 'kitchen',
			subcategory: undefined,
			q: undefined,
			minPrice: 1999,
			maxPrice: undefined,
			inStock: undefined,
			sort: 'newest',
			page: 1,
			size: 24
		});
	});
});
