import { describe, expect, it } from 'vitest';
import { STORE_CURRENCY, type AdminProduct } from '@shop/api';
import { draftFrom, toInput, toUpdate } from './product-form.ts';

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

	it('sends the stock it loaded with the new stock, so the server can apply the difference', () => {
		const draft = { ...draftFrom(product), stock: '10' };
		expect(toUpdate(draft, product)).toMatchObject({ input: { stock: 10, expectedStock: 4 } });
	});

	it('still reports form errors on update', () => {
		const draft = { ...draftFrom(product), stock: '-1' };
		expect(toUpdate(draft, product)).toEqual({ errors: { stock: 'Stock is a whole number, 0 or more.' } });
	});
});
