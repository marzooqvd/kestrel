import { describe, expect, it } from 'vitest';
import { stockStatus } from './stock';

describe('stockStatus', () => {
	it('warns when the server marks the stock as low', () => {
		expect(stockStatus({ stock: 8, lowStock: true })).toEqual({ tone: 'warning', label: 'Only 8 left' });
	});

	it('reads as in stock when the server does not mark it low', () => {
		expect(stockStatus({ stock: 3, lowStock: false })).toEqual({ tone: 'success', label: 'In stock' });
	});

	it('reads as sold out at zero', () => {
		expect(stockStatus({ stock: 0, lowStock: false })).toEqual({ tone: 'danger', label: 'Sold out' });
	});
});
