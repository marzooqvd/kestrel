import { describe, expect, it } from 'vitest';
import { render } from 'svelte/server';
import type { OrderDetail } from '@shop/api';
import RefundDialog from './RefundDialog.svelte';

const order: OrderDetail = {
	id: 'o-1',
	number: 1001,
	status: 'PAID',
	totalCents: 10_000,
	currency: 'usd',
	itemCount: 1,
	customerEmail: 'c@shop.test',
	createdAt: '2026-11-01T00:00:00Z',
	items: [],
	subtotalCents: 10_000,
	refundedCents: 0,
	shippingAddress: null,
	paidAt: '2026-11-01T00:00:00Z',
	refunds: [],
	customer: { id: 'u-1', email: 'c@shop.test', firstName: 'C', lastName: 'D' },
	refundableCents: 4_000,
	allowedTransitions: ['SHIPPED'],
	restocked: false
};

const text = (html: string) => html.replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ');

describe('RefundDialog', () => {
	it('offers the refundable amount the server reports', () => {
		const { body } = render(RefundDialog, { props: { open: true, order, onrefunded: () => {} } });
		expect(text(body)).toContain('Already refunded or pending $60.00');
		expect(text(body)).toContain('Refundable $40.00');
	});

	it('offers to return the items to stock, ticked by default', () => {
		const { body } = render(RefundDialog, { props: { open: true, order, onrefunded: () => {} } });
		expect(text(body)).toContain('Return items to stock');
		expect(body).toMatch(/<input[^>]*type="checkbox"[^>]*checked/);
	});

	it('says so instead when the items already went back', () => {
		const { body } = render(RefundDialog, { props: { open: true, order: { ...order, restocked: true }, onrefunded: () => {} } });
		expect(text(body)).toContain('Items already returned to stock');
		expect(body).not.toMatch(/type="checkbox"/);
	});
});
