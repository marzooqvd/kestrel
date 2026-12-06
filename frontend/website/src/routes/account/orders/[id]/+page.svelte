<script lang="ts">
	import ArrowLeft from '@lucide/svelte/icons/arrow-left';
	import Check from '@lucide/svelte/icons/check';
	import X from '@lucide/svelte/icons/x';
	import { Badge, Card, Price, ProductImage, type Tone } from '@shop/ui';
	import type { Refund } from '@shop/api';
	import OrderStatus from '#lib/components/OrderStatus.svelte';
	import { formatDate, orderTimeline } from '#lib/orders.ts';

	let { data } = $props();

	const order = $derived(data.order);
	const timeline = $derived(orderTimeline(order));
	const refundTone: Record<Refund['status'], Tone> = { PENDING: 'warning', SUCCEEDED: 'success', FAILED: 'danger' };
	const refundLabel: Record<Refund['status'], string> = { PENDING: 'Processing', SUCCEEDED: 'Refunded', FAILED: 'Failed' };
</script>

<svelte:head>
	<title>Order #{order.number} · Kestrel</title>
</svelte:head>

<a href="/account/orders" class="back"><ArrowLeft size={16} aria-hidden="true" /> All orders</a>

<Card padding="lg">
	<div class="head">
		<div>
			<h2 class="title">Order #{order.number}</h2>
			<p class="muted">Placed {formatDate(order.createdAt)}</p>
		</div>
		<OrderStatus status={order.status} />
	</div>

	<ol class="timeline" aria-label="Order progress">
		{#each timeline as step (step.label)}
			<li class={['step', step.state]}>
				<span class="marker" aria-hidden="true">
					{#if step.state === 'done'}<Check size={14} />{:else if step.state === 'stopped'}<X size={14} />{/if}
				</span>
				<span class="step-label">
					{step.label}
					<span class="k-sr-only">{step.state === 'upcoming' ? '(not yet)' : '(done)'}</span>
				</span>
				{#if step.at}<span class="step-date">{formatDate(step.at)}</span>{/if}
			</li>
		{/each}
	</ol>
</Card>

<Card title="Items" padding="lg">
	<ul role="list" class="items">
		{#each order.items as item, i (i)}
			<li class="item">
				<span class="thumb"><ProductImage src={item.imageUrl} alt="" ratio="1" /></span>
				<span class="item-name">
					{item.productName}
					<span class="muted">{item.quantity} × <Price cents={item.unitPriceCents} currency={order.currency} size="sm" /></span>
				</span>
				<Price cents={item.unitPriceCents * item.quantity} currency={order.currency} />
			</li>
		{/each}
	</ul>
	<dl class="totals">
		<div><dt>Subtotal</dt><dd><Price cents={order.subtotalCents} currency={order.currency} /></dd></div>
		{#if order.totalCents !== order.subtotalCents}
			<div><dt>Shipping</dt><dd><Price cents={order.totalCents - order.subtotalCents} currency={order.currency} /></dd></div>
		{/if}
		<div class="grand"><dt>Total</dt><dd><Price cents={order.totalCents} currency={order.currency} size="lg" /></dd></div>
		{#if order.refundedCents > 0}
			<div class="refunded"><dt>Refunded</dt><dd>−<Price cents={order.refundedCents} currency={order.currency} /></dd></div>
		{/if}
	</dl>
</Card>

<div class="split">
	<Card title="Shipping address" padding="lg">
		{#if order.shippingAddress}
			{@const a = order.shippingAddress}
			<address>
				{a.name}<br />
				{a.line1}<br />
				{#if a.line2}{a.line2}<br />{/if}
				{a.city}{a.state ? `, ${a.state}` : ''}
				{a.postalCode}<br />
				{a.country}
			</address>
		{:else}
			<p class="muted">Added once payment is confirmed.</p>
		{/if}
	</Card>

	<Card title="Refunds" padding="lg">
		{#if order.refunds.length}
			<ul role="list" class="refunds">
				{#each order.refunds as refund (refund.id)}
					<li>
						<span>
							<Price cents={refund.amountCents} currency={order.currency} />
							<span class="muted">{formatDate(refund.createdAt)}{refund.reason ? ` · ${refund.reason}` : ''}</span>
						</span>
						<Badge tone={refundTone[refund.status]} size="sm">{refundLabel[refund.status]}</Badge>
					</li>
				{/each}
			</ul>
		{:else}
			<p class="muted">No refunds on this order.</p>
		{/if}
	</Card>
</div>

<style>
	.back {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1-5);
		align-self: flex-start;
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		text-decoration: none;
		color: var(--color-text-muted);
		border-radius: var(--radius-xs);
	}
	.back:hover {
		color: var(--color-text);
	}
	.head {
		display: flex;
		flex-wrap: wrap;
		align-items: flex-start;
		justify-content: space-between;
		gap: var(--space-3);
		margin-bottom: var(--space-6);
	}
	.title {
		font-size: var(--text-xl);
	}
	.muted {
		font-size: var(--text-sm);
	}

	/* Vertical on phones; one row from 640px, so a step never wraps away from its connector. */
	.timeline {
		display: flex;
		flex-direction: column;
		gap: var(--space-5);
		padding: 0;
		list-style: none;
	}
	.step {
		position: relative;
		display: flex;
		flex-direction: column;
		gap: var(--space-1);
		padding-left: var(--space-10);
		font-size: var(--text-sm);
	}
	.step::before {
		content: '';
		position: absolute;
		top: 1.375rem;
		bottom: calc(-1 * var(--space-5));
		left: 0.625rem;
		width: 2px;
		background: var(--color-border);
	}
	.step:last-child::before {
		display: none;
	}
	.step.done::before {
		background: var(--color-accent);
	}
	.marker {
		position: absolute;
		top: 0;
		left: 0;
		display: grid;
		place-items: center;
		width: 1.375rem;
		height: 1.375rem;
		border-radius: var(--radius-full);
		border: 2px solid var(--color-border-strong);
		background: var(--color-surface);
	}
	@media (min-width: 640px) {
		.timeline {
			display: grid;
			grid-auto-flow: column;
			grid-auto-columns: minmax(0, 1fr);
			gap: var(--space-4);
		}
		.step {
			padding: var(--space-8) 0 0;
		}
		.step::before {
			top: 0.625rem;
			bottom: auto;
			left: 1.75rem;
			right: calc(-1 * var(--space-4));
			width: auto;
			height: 2px;
		}
	}
	.done .marker {
		border-color: var(--color-accent);
		background: var(--color-accent);
		color: var(--color-accent-fg);
	}
	.stopped .marker {
		border-color: var(--color-text-subtle);
		background: var(--color-text-subtle);
		color: var(--color-surface);
	}
	.step-label {
		font-weight: var(--weight-medium);
	}
	.upcoming .step-label {
		color: var(--color-text-muted);
		font-weight: var(--weight-regular);
	}
	.step-date {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}

	.items {
		display: flex;
		flex-direction: column;
		gap: var(--space-4);
	}
	.item {
		display: grid;
		grid-template-columns: 3.5rem 1fr auto;
		align-items: center;
		gap: var(--space-4);
		font-size: var(--text-sm);
	}
	.item-name {
		display: flex;
		flex-direction: column;
		gap: var(--space-0-5);
		font-weight: var(--weight-medium);
	}
	.item-name .muted {
		display: flex;
		align-items: baseline;
		gap: var(--space-1);
		font-weight: var(--weight-regular);
	}
	.totals {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		margin-top: var(--space-6);
		padding-top: var(--space-4);
		border-top: 1px solid var(--color-border-subtle);
		font-size: var(--text-sm);
	}
	.totals div {
		display: flex;
		justify-content: space-between;
		align-items: baseline;
	}
	.grand {
		font-weight: var(--weight-semibold);
	}
	.refunded dd {
		display: flex;
		color: var(--color-success-text);
	}

	.split {
		display: grid;
		gap: var(--space-6);
	}
	address {
		font-style: normal;
		font-size: var(--text-sm);
		line-height: var(--leading-relaxed);
	}
	.refunds {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
	}
	.refunds li {
		display: flex;
		align-items: flex-start;
		justify-content: space-between;
		gap: var(--space-3);
	}
	.refunds li > span {
		display: flex;
		flex-direction: column;
		font-weight: var(--weight-medium);
	}
	@media (min-width: 900px) {
		.split {
			grid-template-columns: 1fr 1fr;
		}
	}
</style>
