<script lang="ts">
	import Package from '@lucide/svelte/icons/package';
	import ChevronRight from '@lucide/svelte/icons/chevron-right';
	import { Button, Card, EmptyState, Pagination, Price } from '@shop/ui';
	import { goto } from '$app/navigation';
	import OrderStatus from '#lib/components/OrderStatus.svelte';
	import { formatDate } from '#lib/orders.ts';

	let { data } = $props();
</script>

<svelte:head>
	<title>Orders · Kestrel</title>
</svelte:head>

<Card title="Orders" padding={data.orders.content.length ? 'none' : 'lg'}>
	{#if data.orders.content.length}
		<ul role="list" class="orders">
			{#each data.orders.content as order (order.id)}
				<li>
					<a href="/account/orders/{order.id}" class="order">
						<span class="main">
							<span class="number">Order #{order.number}</span>
							<span class="meta">
								{formatDate(order.createdAt)} · {order.itemCount} {order.itemCount === 1 ? 'item' : 'items'}
							</span>
						</span>
						<span class="status"><OrderStatus status={order.status} /></span>
						<Price cents={order.totalCents} currency={order.currency} class="total" />
						<ChevronRight size={16} aria-hidden="true" class="chevron" />
					</a>
				</li>
			{/each}
		</ul>
	{:else}
		<EmptyState icon={Package} title="No orders yet" description="When you place an order, you can follow it here.">
			{#snippet actions()}<Button href="/shop">Start shopping</Button>{/snippet}
		</EmptyState>
	{/if}
</Card>

<div class="pages">
	<Pagination
		page={data.orders.page}
		totalPages={data.orders.totalPages}
		onchange={(page) => goto(page ? `?page=${page + 1}` : '?')}
	/>
</div>

<style>
	.orders li + li {
		border-top: 1px solid var(--color-border-subtle);
	}
	.order {
		display: grid;
		grid-template-columns: 1fr auto;
		grid-template-areas:
			'main total'
			'status status';
		align-items: center;
		gap: var(--space-2) var(--space-4);
		padding: var(--space-4) var(--space-5);
		text-decoration: none;
	}
	.order:hover {
		background: var(--color-surface-muted);
	}
	.order:focus-visible {
		position: relative;
	}
	.main {
		grid-area: main;
		display: flex;
		flex-direction: column;
		min-width: 0;
	}
	.number {
		font-weight: var(--weight-semibold);
	}
	.meta {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.status {
		grid-area: status;
		justify-self: start;
	}
	.order :global(.total) {
		grid-area: total;
		font-weight: var(--weight-medium);
	}
	.order :global(.chevron) {
		display: none;
	}
	.pages {
		display: flex;
		justify-content: center;
	}
	@media (min-width: 640px) {
		.order {
			grid-template-columns: 1fr 10rem 6rem auto;
			grid-template-areas: 'main status total chevron';
		}
		.order :global(.total) {
			text-align: right;
		}
		.order :global(.chevron) {
			display: block;
			grid-area: chevron;
			color: var(--color-text-subtle);
		}
	}
</style>
