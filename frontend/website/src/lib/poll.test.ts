import { describe, expect, it } from 'vitest';
import { ApiError, type DataRequest, type OrderDetail, type OrderStatus } from '@shop/api';
import { awaitDeletion, orderSettled, pollUntil } from './poll';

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
		const polling = pollUntil(server.load, orderSettled, { intervalMs: 10_000, signal: controller.signal });
		await new Promise((resolve) => setTimeout(resolve, 0));

		controller.abort();

		expect((await polling).status).toBe('PENDING_PAYMENT');
		expect(server.calls()).toBe(1);
	});
});

function deletionSequence(...steps: (DataRequest['status'] | Error)[]) {
	let calls = 0;
	const load = async () => {
		const step = steps[Math.min(calls, steps.length - 1)]!;
		calls++;
		if (step instanceof Error) throw step;
		const request: DataRequest = { id: 'd-2', type: 'DELETE', status: step, downloadUrl: null, createdAt: '', completedAt: null };
		return [request];
	};
	return { load, calls: () => calls };
}

const problem = (status: number) => new ApiError({ status, title: '', detail: '', code: 0, timestamp: '' });

describe('waiting for an account deletion on the privacy page', () => {
	it('reports COMPLETED once the request completes', async () => {
		const server = deletionSequence('PENDING', 'PROCESSING', 'COMPLETED');
		expect(await awaitDeletion(server.load, 'd-2', { intervalMs: 0 })).toBe('COMPLETED');
		expect(server.calls()).toBe(3);
	});

	it('reports FAILED, when the account still exists', async () => {
		const server = deletionSequence('PROCESSING', 'FAILED');
		expect(await awaitDeletion(server.load, 'd-2', { intervalMs: 0 })).toBe('FAILED');
	});

	it('reports COMPLETED when the session ends, because a deleted account loses access at its next request', async () => {
		const server = deletionSequence('PROCESSING', problem(401));
		expect(await awaitDeletion(server.load, 'd-2', { intervalMs: 0 })).toBe('COMPLETED');
	});

	it('rejects on any other error instead of guessing the outcome', async () => {
		const server = deletionSequence('PROCESSING', problem(503));
		await expect(awaitDeletion(server.load, 'd-2', { intervalMs: 0 })).rejects.toMatchObject({ status: 503 });
	});

	it('still reports the request in progress when it gives up', async () => {
		const server = deletionSequence('PROCESSING');
		expect(await awaitDeletion(server.load, 'd-2', { intervalMs: 0, maxAttempts: 3 })).toBe('PROCESSING');
	});
});
