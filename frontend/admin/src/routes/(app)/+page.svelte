<script lang="ts">
	import { STORE_CURRENCY, type OrderSummary } from '@shop/api';
	import { Alert, Badge, Button, Card, EmptyState, ProductImage, Skeleton, StatCard, Table, formatMoney, stockStatus } from '@shop/ui';
	import Banknote from '@lucide/svelte/icons/banknote';
	import CircleCheck from '@lucide/svelte/icons/circle-check';
	import PackageCheck from '@lucide/svelte/icons/package-check';
	import Receipt from '@lucide/svelte/icons/receipt';
	import Users from '@lucide/svelte/icons/users';
	import { api } from '#lib/api.ts';
	import { formatDate } from '#lib/format.ts';
	import { resource } from '#lib/resource.svelte.ts';
	import OrderStatusBadge from '#lib/components/OrderStatusBadge.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import RevenueChart from '#lib/components/RevenueChart.svelte';

	const stats = resource(() => api.admin.stats());
	const count = new Intl.NumberFormat('en-US');

	const orderColumns = [
		{ key: 'number', label: 'Order', width: '6rem' },
		{ key: 'customer', label: 'Customer' },
		{ key: 'status', label: 'Status' },
		{ key: 'total', label: 'Total', align: 'end' as const },
		{ key: 'date', label: 'Date', align: 'end' as const }
	];
</script>

<PageHeader title="Overview" description="How the store has done over the last 30 days." />

{#if stats.error}
	<Alert tone="danger" title="Couldn’t load the overview">
		{stats.error}
		{#snippet actions()}<Button size="sm" variant="secondary" onclick={stats.reload}>Try again</Button>{/snippet}
	</Alert>
{:else if !stats.data}
	<div class="stats">
		{#each { length: 4 }, i (i)}<Skeleton height="7.5rem" radius="xl" />{/each}
	</div>
	<Skeleton height="18rem" radius="xl" />
{:else}
	{@const s = stats.data}
	<div class="stats">
		<StatCard label="Revenue" value={formatMoney(s.revenueCents, STORE_CURRENCY)} icon={Banknote} hint="Paid orders minus refunds" />
		<StatCard label="Orders" value={count.format(s.ordersCount)} icon={Receipt} hint="All statuses" />
		<StatCard label="Paid orders" value={count.format(s.paidOrdersCount)} icon={CircleCheck} hint="Payment received" />
		<StatCard label="Customers" value={count.format(s.customersCount)} icon={Users} hint="Registered accounts" />
	</div>

	<Card title="Revenue" description="Per day, last 30 days">
		<RevenueChart data={s.revenueByDay} />
	</Card>

	<div class="split">
		<Card title="Recent orders" padding="none">
			{#snippet actions()}<Button href="/orders" variant="ghost" size="sm">View all</Button>{/snippet}
			<Table dense columns={orderColumns} rows={s.recentOrders} caption="Recent orders">
				{#snippet cell(order: OrderSummary, column)}
					{#if column.key === 'number'}
						<a class="row-link num" href="/orders/{order.id}">#{order.number}</a>
					{:else if column.key === 'customer'}
						{@const [name, domain] = order.customerEmail.split(/(?<=@)/)}
						<span class="muted email">{name}<wbr />{domain}</span>
					{:else if column.key === 'status'}
						<OrderStatusBadge status={order.status} />
					{:else if column.key === 'total'}
						<span class="num">{formatMoney(order.totalCents, order.currency)}</span>
					{:else}
						<span class="muted nowrap">{formatDate(order.createdAt)}</span>
					{/if}
				{/snippet}
				{#snippet empty()}No orders yet.{/snippet}
			</Table>
		</Card>

		<Card title="Low stock" description="Active products with 5 or fewer left" padding="none">
			{#if s.lowStock.length}
				<ul class="stock" role="list">
					{#each s.lowStock as product (product.id)}
						{@const stock = stockStatus(product)}
						<li>
							<ProductImage src={product.imageUrl} alt="" ratio="1" class="thumb" />
							<a class="row-link name" href="/products/{product.id}">{product.name}</a>
							<Badge tone={stock.tone} size="sm">{product.stock === 0 ? 'Sold out' : `${product.stock} left`}</Badge>
						</li>
					{/each}
				</ul>
			{:else}
				<EmptyState icon={PackageCheck} title="Stock looks healthy" description="No active product is down to 5 or fewer." />
			{/if}
		</Card>
	</div>
{/if}

<style>
	.stats {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-4);
		margin-bottom: var(--space-4);
	}
	@media (min-width: 1100px) {
		.stats {
			grid-template-columns: repeat(4, minmax(0, 1fr));
		}
	}
	.split {
		display: grid;
		gap: var(--space-4);
		margin-top: var(--space-4);
	}
	@media (min-width: 1100px) {
		.split {
			grid-template-columns: minmax(0, 1.7fr) minmax(0, 1fr);
			align-items: start;
		}
	}
	.stock {
		display: grid;
	}
	.stock li {
		position: relative;
		display: grid;
		grid-template-columns: 2.5rem minmax(0, 1fr) auto;
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-2-5) var(--space-6);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.stock li:last-child {
		border-bottom: 0;
	}
	.stock li:hover {
		background: var(--color-surface-muted);
	}
	.stock :global(.thumb) {
		border-radius: var(--radius-sm);
	}
	.email {
		overflow-wrap: anywhere;
	}
	.name {
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: var(--text-sm);
	}
</style>
