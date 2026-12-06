import type { OrderDetail, OrderStatus } from '@shop/api';
import type { Tone } from '@shop/ui';

export const statusMeta: Record<OrderStatus, { label: string; tone: Tone }> = {
	PENDING_PAYMENT: { label: 'Awaiting payment', tone: 'warning' },
	PAID: { label: 'Paid', tone: 'info' },
	SHIPPED: { label: 'Shipped', tone: 'accent' },
	DELIVERED: { label: 'Delivered', tone: 'success' },
	CANCELLED: { label: 'Cancelled', tone: 'neutral' },
	PARTIALLY_REFUNDED: { label: 'Partially refunded', tone: 'warning' },
	REFUNDED: { label: 'Refunded', tone: 'neutral' }
};

export type TimelineStep = { label: string; state: 'done' | 'upcoming' | 'stopped'; at?: string | null };

/** How far along the normal path each status is. Refunds happen after payment; when isn't known beyond that. */
const reached: Record<OrderStatus, number> = {
	PENDING_PAYMENT: 0,
	PAID: 1,
	SHIPPED: 2,
	DELIVERED: 3,
	CANCELLED: 0,
	PARTIALLY_REFUNDED: 1,
	REFUNDED: 1
};

export function orderTimeline(order: OrderDetail): TimelineStep[] {
	const path = [
		{ label: 'Order placed', at: order.createdAt },
		{ label: 'Paid', at: order.paidAt },
		{ label: 'Shipped' },
		{ label: 'Delivered' }
	];
	const done = reached[order.status];
	const steps: TimelineStep[] = path.map((step, i) => ({ ...step, state: i <= done ? 'done' : 'upcoming' }));
	if (order.status === 'CANCELLED' || order.status === 'REFUNDED' || order.status === 'PARTIALLY_REFUNDED') {
		const at = order.refunds.findLast((r) => r.status === 'SUCCEEDED')?.createdAt;
		return [...steps.slice(0, done + 1), { label: statusMeta[order.status].label, state: 'stopped', at }];
	}
	return steps;
}

export const formatDate = (iso: string) =>
	new Date(iso).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
