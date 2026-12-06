import { describe, expect, it } from 'vitest';
import type { OrderDetail, OrderStatus } from '@shop/api';
import { orderSettled, pollUntil } from './poll';

/** A fake GET /orders/{id} that answers with each status in turn, then keeps the last one. */
function orderSequence(...statuses: OrderStatus[]) {
	let calls = 0;
	const load = async () => {
		const status = statuses[Math.min(calls, statuses.length - 1)]!;
		calls++;
		return { id: 'o1', status } as OrderDetail;
	};
	return { load, calls: () => calls };
}

describe('waiting for the Stripe webhook on the success page', () => {
	it('stops as soon as the order is paid', async () => {
		const server = orderSequence('PENDING_PAYMENT', 'PENDING_PAYMENT', 'PAID', 'PAID');

		const order = await pollUntil(server.load, orderSettled, { intervalMs: 0 });

		expect(order.status).toBe('PAID');
		expect(server.calls()).toBe(3);
	});

	it('stops when the order is cancelled', async () => {
		const server = orderSequence('PENDING_PAYMENT', 'CANCELLED');
		expect((await pollUntil(server.load, orderSettled, { intervalMs: 0 })).status).toBe('CANCELLED');
		expect(server.calls()).toBe(2);
	});

	it('gives up after maxAttempts and returns the still-pending order', async () => {
		const server = orderSequence('PENDING_PAYMENT');

		const order = await pollUntil(server.load, orderSettled, { intervalMs: 0, maxAttempts: 4 });

		expect(order.status).toBe('PENDING_PAYMENT');
		expect(server.calls()).toBe(4);
	});

	it('stops when aborted, for example when the shopper leaves the page', async () => {
		const server = orderSequence('PENDING_PAYMENT');
		const controller = new AbortController();
		// A 10 s interval: if abort didn't cut the wait short, the test would time out.
		const polling = pollUntil(server.load, orderSettled, { intervalMs: 10_000, signal: controller.signal });
		await new Promise((resolve) => setTimeout(resolve, 0));

		controller.abort();

		expect((await polling).status).toBe('PENDING_PAYMENT');
		expect(server.calls()).toBe(1);
	});
});
