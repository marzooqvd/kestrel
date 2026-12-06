import type { OrderDetail, OrderStatus, Refund } from '@shop/api';
import type { Tone } from '@shop/ui';

export const orderStatuses: Record<OrderStatus, { label: string; tone: Tone }> = {
	PENDING_PAYMENT: { label: 'Pending payment', tone: 'warning' },
	PAID: { label: 'Paid', tone: 'info' },
	SHIPPED: { label: 'Shipped', tone: 'accent' },
	DELIVERED: { label: 'Delivered', tone: 'success' },
	CANCELLED: { label: 'Cancelled', tone: 'neutral' },
	PARTIALLY_REFUNDED: { label: 'Partially refunded', tone: 'warning' },
	REFUNDED: { label: 'Refunded', tone: 'neutral' }
};

export const refundStatuses: Record<Refund['status'], { label: string; tone: Tone }> = {
	PENDING: { label: 'Pending', tone: 'warning' },
	SUCCEEDED: { label: 'Succeeded', tone: 'success' },
	FAILED: { label: 'Failed', tone: 'danger' }
};

/** The status changes staff may make by hand, per the contract. Everything else the webhook drives. */
export const transitions: Record<OrderStatus, { to: OrderStatus; label: string; danger?: boolean }[]> = {
	PENDING_PAYMENT: [{ to: 'CANCELLED', label: 'Cancel order', danger: true }],
	PAID: [{ to: 'SHIPPED', label: 'Mark as shipped' }],
	SHIPPED: [{ to: 'DELIVERED', label: 'Mark as delivered' }],
	DELIVERED: [],
	CANCELLED: [],
	PARTIALLY_REFUNDED: [],
	REFUNDED: []
};

const refundableStatuses: OrderStatus[] = ['PAID', 'SHIPPED', 'DELIVERED', 'PARTIALLY_REFUNDED'];

type RefundableOrder = Pick<OrderDetail, 'status' | 'totalCents' | 'refundedCents' | 'refunds'>;

/**
 * What may still be refunded: the total minus settled refunds minus refunds still in flight,
 * the same rule the API enforces. Zero when the order's status doesn't allow refunds.
 */
export function refundableCents(order: RefundableOrder): number {
	if (!refundableStatuses.includes(order.status)) return 0;
	const pending = order.refunds.filter((r) => r.status === 'PENDING').reduce((sum, r) => sum + r.amountCents, 0);
	return Math.max(0, order.totalCents - order.refundedCents - pending);
}

export const hasPendingRefund = (order: Pick<OrderDetail, 'refunds'>) =>
	order.refunds.some((r) => r.status === 'PENDING');
