import { describe, expect, it } from 'vitest';
import type { OrderStatus, Refund } from '@shop/api';
import { refundableCents, transitions } from './orders.ts';

const refund = (amountCents: number, status: Refund['status']): Refund => ({
	id: `r-${amountCents}-${status}`,
	amountCents,
	status,
	reason: null,
	createdAt: '2026-11-01T00:00:00Z'
});
const order = (status: OrderStatus, refundedCents = 0, refunds: Refund[] = []) => ({
	status,
	totalCents: 10_000,
	refundedCents,
	refunds
});

describe('refundable amount', () => {
	it('is the whole total for a paid order with no refunds', () => {
		expect(refundableCents(order('PAID'))).toBe(10_000);
		expect(refundableCents(order('DELIVERED'))).toBe(10_000);
	});

	it('subtracts settled refunds and refunds still pending, but not failed ones', () => {
		const o = order('PARTIALLY_REFUNDED', 2_500, [
			refund(2_500, 'SUCCEEDED'),
			refund(1_000, 'PENDING'),
			refund(4_000, 'FAILED')
		]);
		expect(refundableCents(o)).toBe(6_500);
	});

	it('is zero for orders that cannot be refunded', () => {
		for (const status of ['PENDING_PAYMENT', 'CANCELLED', 'REFUNDED'] as const) {
			expect(refundableCents(order(status))).toBe(0);
		}
	});

	it('never goes below zero', () => {
		expect(refundableCents(order('SHIPPED', 8_000, [refund(8_000, 'SUCCEEDED'), refund(5_000, 'PENDING')]))).toBe(0);
	});
});

describe('status transitions', () => {
	it('allows only PAID → SHIPPED → DELIVERED and PENDING_PAYMENT → CANCELLED', () => {
		const allowed = Object.entries(transitions).flatMap(([from, list]) => list.map((t) => `${from}→${t.to}`));
		expect(allowed.toSorted()).toEqual(['PAID→SHIPPED', 'PENDING_PAYMENT→CANCELLED', 'SHIPPED→DELIVERED']);
	});
});
