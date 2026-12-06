<script lang="ts">
	import CircleCheck from '@lucide/svelte/icons/circle-check';
	import CircleX from '@lucide/svelte/icons/circle-x';
	import Clock from '@lucide/svelte/icons/clock';
	import type { OrderDetail } from '@shop/api';
	import { Alert, Button, Card, Price, Spinner } from '@shop/ui';
	import { page } from '$app/state';
	import { api, errorMessage } from '#lib/api.ts';
	import { orderSettled, pollUntil } from '#lib/poll.ts';
	import { cart } from '#lib/state.svelte.ts';

	/** confirming: waiting on the Stripe webhook. slow: gave up waiting, the order is still pending. */
	type View =
		| { kind: 'confirming' }
		| { kind: 'paid' | 'cancelled' | 'slow'; order: OrderDetail }
		| { kind: 'error'; message: string };

	const orderId = $derived(page.url.searchParams.get('order'));
	let view = $state<View>({ kind: 'confirming' });

	$effect(() => {
		if (!orderId) return void (view = { kind: 'error', message: 'This link doesn’t name an order.' });
		const id = orderId;
		const controller = new AbortController();
		view = { kind: 'confirming' };
		pollUntil(() => api.orders.get(id), orderSettled, { signal: controller.signal })
			.then((order) => {
				if (controller.signal.aborted) return;
				const kind = order.status === 'PENDING_PAYMENT' ? 'slow' : order.status === 'CANCELLED' ? 'cancelled' : 'paid';
				view = { kind, order };
				// The webhook emptied the server cart.
				if (kind === 'paid') cart.refresh().catch(() => {});
			})
			.catch((error) => (view = { kind: 'error', message: errorMessage(error) }));
		return () => controller.abort();
	});
</script>

<svelte:head>
	<title>Order confirmation · Kestrel</title>
</svelte:head>

<div class="k-container page narrow">
	{#if view.kind === 'confirming'}
		<div class="status" role="status">
			<Spinner size={28} label="Confirming your payment" />
			<h1 class="page-title k-display">Confirming your payment…</h1>
			<p class="muted">This usually takes a few seconds. Please keep this page open.</p>
		</div>
	{:else if view.kind === 'error'}
		<Alert tone="danger" title="We couldn’t load your order">{view.message}</Alert>
		<div class="actions"><Button variant="secondary" href="/account/orders">View your orders</Button></div>
	{:else}
		{@const order = view.order}
		<div class="status">
			{#if view.kind === 'paid'}
				<span class="icon k-tone-success"><CircleCheck size={32} aria-hidden="true" /></span>
				<h1 class="page-title k-display">Thank you for your order</h1>
				<p class="muted">Order #{order.number} is confirmed. A receipt is on its way to {order.customerEmail}.</p>
			{:else if view.kind === 'cancelled'}
				<span class="icon k-tone-danger"><CircleX size={32} aria-hidden="true" /></span>
				<h1 class="page-title k-display">Payment not completed</h1>
				<p class="muted">Order #{order.number} was cancelled and you haven’t been charged. Your cart is as you left it.</p>
			{:else}
				<span class="icon k-tone-warning"><Clock size={32} aria-hidden="true" /></span>
				<h1 class="page-title k-display">Still confirming</h1>
				<p class="muted">Stripe hasn’t confirmed order #{order.number} yet. It will appear in your orders once it does.</p>
			{/if}
		</div>

		<Card title="Order #{order.number}" padding="lg">
			<ul role="list" class="items">
				{#each order.items as item, i (i)}
					<li>
						<span>{item.productName} <span class="muted">× {item.quantity}</span></span>
						<Price cents={item.unitPriceCents * item.quantity} currency={order.currency} />
					</li>
				{/each}
			</ul>
			<p class="total"><span>Total</span><Price cents={order.totalCents} currency={order.currency} size="lg" /></p>
		</Card>

		<div class="actions">
			{#if view.kind === 'cancelled'}
				<Button href="/cart">Back to cart</Button>
			{:else}
				<Button href="/account/orders/{order.id}">View order</Button>
				<Button variant="secondary" href="/shop">Keep shopping</Button>
			{/if}
		</div>
	{/if}
</div>

<style>
	.narrow {
		max-width: 40rem;
	}
	.status {
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: var(--space-3);
		margin-bottom: var(--space-8);
		text-align: center;
	}
	.status .page-title {
		font-size: var(--text-4xl);
	}
	.icon {
		display: grid;
		place-items: center;
		width: 4rem;
		height: 4rem;
		border-radius: var(--radius-full);
		background: var(--tone-subtle);
		color: var(--tone-solid);
	}
	.items {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
		font-size: var(--text-sm);
	}
	.items li,
	.total {
		display: flex;
		justify-content: space-between;
		gap: var(--space-4);
	}
	.total {
		margin-top: var(--space-4);
		padding-top: var(--space-4);
		border-top: 1px solid var(--color-border-subtle);
		align-items: baseline;
		font-weight: var(--weight-medium);
	}
	.actions {
		display: flex;
		flex-wrap: wrap;
		justify-content: center;
		gap: var(--space-3);
		margin-top: var(--space-8);
	}
</style>
