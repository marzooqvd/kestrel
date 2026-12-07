import { ApiError, type DataRequest, type OrderDetail } from '@shop/api';

type PollOptions = { intervalMs?: number; maxAttempts?: number; signal?: AbortSignal };

export async function pollUntil<T>(
	load: () => Promise<T>,
	done: (value: T) => boolean,
	{ intervalMs = 1500, maxAttempts = 40, signal }: PollOptions = {}
): Promise<T> {
	for (let attempt = 1; ; attempt++) {
		const value = await load();
		if (done(value) || attempt >= maxAttempts || signal?.aborted) return value;
		await new Promise<void>((resolve) => {
			const timer = setTimeout(resolve, intervalMs);
			signal?.addEventListener('abort', () => (clearTimeout(timer), resolve()), { once: true });
		});
		if (signal?.aborted) return value;
	}
}

export const orderSettled = (order: OrderDetail) => order.status !== 'PENDING_PAYMENT';

export async function awaitDeletion(load: () => Promise<DataRequest[]>, id: string, options?: PollOptions) {
	const statusIn = (list: DataRequest[]) => list.find((r) => r.id === id)?.status;
	try {
		return statusIn(await pollUntil(load, (list) => ['COMPLETED', 'FAILED'].includes(statusIn(list) ?? ''), options));
	} catch (error) {
		if (error instanceof ApiError && error.status === 401) return 'COMPLETED';
		throw error;
	}
}
