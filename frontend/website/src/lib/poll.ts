import type { OrderDetail } from '@shop/api';

type PollOptions = { intervalMs?: number; maxAttempts?: number; signal?: AbortSignal };

/**
 * Calls `load`, then calls it again every `intervalMs` until `done` accepts the result, `maxAttempts` loads
 * have run, or `signal` aborts. Resolves to the last result, which the caller checks with `done` again.
 */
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

/** The Stripe webhook has decided the order: paid (or later), or cancelled. */
export const orderSettled = (order: OrderDetail) => order.status !== 'PENDING_PAYMENT';
