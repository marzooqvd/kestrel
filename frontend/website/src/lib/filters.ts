import type { ProductQuery, ProductSort } from '@shop/api';
import { minorDigits } from '@shop/ui/format';

/**
 * The catalog's filter state. Category and subcategory live in the path (/shop/kitchen/serveware),
 * everything else in the query string, so a URL is the whole state: shareable, and back/forward just works.
 */
export type CatalogFilters = {
	category: string | null;
	subcategory: string | null;
	q: string;
	/** Whole currency units, as the shopper types them. */
	minPrice: number | null;
	maxPrice: number | null;
	inStock: boolean;
	sort: ProductSort;
	/** Zero-based like the API. The URL shows it one-based. */
	page: number;
};

export const PAGE_SIZE = 24;

export const sortOptions: { value: ProductSort; label: string }[] = [
	{ value: 'newest', label: 'Newest' },
	{ value: 'price_asc', label: 'Price: low to high' },
	{ value: 'price_desc', label: 'Price: high to low' },
	{ value: 'name_asc', label: 'Name: A to Z' }
];

const isSort = (value: string | null): value is ProductSort => sortOptions.some((s) => s.value === value);

function readPrice(value: string | null): number | null {
	if (!value) return null;
	const n = Number(value);
	return Number.isFinite(n) && n >= 0 ? n : null;
}

export function parseFilters(
	params: { category?: string; subcategory?: string },
	search: URLSearchParams
): CatalogFilters {
	const sort = search.get('sort');
	const page = Number.parseInt(search.get('page') ?? '', 10);
	return {
		category: params.category ?? null,
		subcategory: (params.category && params.subcategory) || null,
		q: search.get('q')?.trim() ?? '',
		minPrice: readPrice(search.get('min')),
		maxPrice: readPrice(search.get('max')),
		inStock: search.get('inStock') === '1',
		sort: isSort(sort) ? sort : 'newest',
		page: page > 1 ? page - 1 : 0
	};
}

/** The URL for a filter state. Defaults stay out of it, so the plain category link is just /shop/kitchen. */
export function filtersHref(filters: CatalogFilters): string {
	let path = '/shop';
	if (filters.category) path += `/${encodeURIComponent(filters.category)}`;
	if (filters.category && filters.subcategory) path += `/${encodeURIComponent(filters.subcategory)}`;
	const search = new URLSearchParams();
	if (filters.q) search.set('q', filters.q);
	if (filters.minPrice !== null) search.set('min', String(filters.minPrice));
	if (filters.maxPrice !== null) search.set('max', String(filters.maxPrice));
	if (filters.inStock) search.set('inStock', '1');
	if (filters.sort !== 'newest') search.set('sort', filters.sort);
	if (filters.page > 0) search.set('page', String(filters.page + 1));
	const query = search.toString();
	return query ? `${path}?${query}` : path;
}

/** Any change other than paging starts again from the first page. */
export function withFilters(filters: CatalogFilters, patch: Partial<CatalogFilters>): CatalogFilters {
	return { ...filters, page: 0, ...patch };
}

export const hasNarrowing = (f: CatalogFilters) => !!f.q || f.minPrice !== null || f.maxPrice !== null || f.inStock;

export const STORE_CURRENCY = 'usd';

const toMinor = (units: number | null) => (units === null ? undefined : Math.round(units * 10 ** minorDigits(STORE_CURRENCY)));

export function toProductQuery(filters: CatalogFilters): ProductQuery {
	return {
		category: filters.category ?? undefined,
		subcategory: filters.subcategory ?? undefined,
		q: filters.q || undefined,
		minPrice: toMinor(filters.minPrice),
		maxPrice: toMinor(filters.maxPrice),
		inStock: filters.inStock || undefined,
		sort: filters.sort,
		page: filters.page,
		size: PAGE_SIZE
	};
}
