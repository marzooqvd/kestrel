<script lang="ts">
	import type { OrderStatus, OrderSummary } from '@shop/api';
	import { EmptyState, Select, Table, formatMoney } from '@shop/ui';
	import ReceiptText from '@lucide/svelte/icons/receipt-text';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api.ts';
	import { formatDateTime } from '#lib/format.ts';
	import { orderStatuses } from '#lib/orders.ts';
	import { resource, withParams } from '#lib/resource.svelte.ts';
	import ListPanel from '#lib/components/ListPanel.svelte';
	import OrderStatusBadge from '#lib/components/OrderStatusBadge.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import SearchInput from '#lib/components/SearchInput.svelte';

	const params = $derived(page.url.searchParams);
	const orders = resource(() =>
		api.admin.orders.list({
			status: (params.get('status') as OrderStatus | null) ?? undefined,
			q: params.get('q') ?? undefined,
			page: Number(params.get('page') ?? 0),
			size: 20
		})
	);

	const filter = (updates: Record<string, string | null>) =>
		goto(withParams(page.url, { page: null, ...updates }), { reset: false, replace: true });

	const columns = [
		{ key: 'number', label: 'Order', width: '7rem' },
		{ key: 'date', label: 'Placed' },
		{ key: 'customer', label: 'Customer' },
		{ key: 'status', label: 'Status' },
		{ key: 'items', label: 'Items', align: 'end' as const },
		{ key: 'total', label: 'Total', align: 'end' as const }
	];
</script>

<PageHeader title="Orders" description="Every order, newest first. Open one to ship it, cancel it or refund it." />

<ListPanel
	data={orders.data}
	loading={orders.loading}
	error={orders.error}
	onretry={orders.reload}
	onpage={(p) => goto(withParams(page.url, { page: p || null }), { reset: false })}
>
	{#snippet toolbar()}
		<SearchInput label="Search orders" placeholder="Order number or customer email" value={params.get('q') ?? ''} onsearch={(q) => filter({ q })} />
		<Select
			size="sm"
			aria-label="Status"
			value={params.get('status') ?? ''}
			options={[
				{ value: '', label: 'All statuses' },
				...Object.entries(orderStatuses).map(([value, meta]) => ({ value, label: meta.label }))
			]}
			onchange={(e) => filter({ status: e.currentTarget.value })}
		/>
	{/snippet}

	<Table dense {columns} rows={orders.data?.content ?? []} caption="Orders">
		{#snippet cell(order: OrderSummary, column)}
			{#if column.key === 'number'}
				<a class="row-link num" href="/orders/{order.id}">#{order.number}</a>
			{:else if column.key === 'date'}
				<span class="muted nowrap">{formatDateTime(order.createdAt)}</span>
			{:else if column.key === 'customer'}
				{order.customerEmail}
			{:else if column.key === 'status'}
				<OrderStatusBadge status={order.status} />
			{:else if column.key === 'items'}
				<span class="num muted">{order.itemCount}</span>
			{:else}
				<span class="num">{formatMoney(order.totalCents, order.currency)}</span>
			{/if}
		{/snippet}
		{#snippet empty()}
			<EmptyState icon={ReceiptText} title="No orders match" description="Try another search or status." />
		{/snippet}
	</Table>
</ListPanel>
