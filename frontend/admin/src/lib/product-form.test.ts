import { describe, expect, it } from 'vitest';
import { STORE_CURRENCY, type AdminProduct } from '@shop/api';
import { draftFrom, toInput } from './product-form.ts';

const product: AdminProduct = {
	id: 'p-1',
	slug: 'pitcher',
	name: 'Pitcher',
	priceCents: 6800,
	currency: 'eur',
	stock: 4,
	lowStock: true,
	imageUrl: null,
	category: { id: 'c-1', name: 'Kitchen', slug: 'kitchen' },
	subcategory: null,
	description: '',
	images: [],
	attributes: {},
	layout: { blocks: [] },
	categoryId: 'c-1',
	active: true,
	layoutOverride: null,
	createdAt: '',
	updatedAt: ''
};

describe('product form', () => {
	it('saves the price in the store currency', () => {
		const result = toInput(draftFrom(product));
		expect(result).toMatchObject({ input: { priceCents: 6800, currency: STORE_CURRENCY } });
	});
});
