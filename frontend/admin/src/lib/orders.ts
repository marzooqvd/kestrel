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

export const hasPendingRefund = (order: Pick<OrderDetail, 'refunds'>) =>
	order.refunds.some((r) => r.status === 'PENDING');
