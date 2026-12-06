<script lang="ts">
	import Lock from '@lucide/svelte/icons/lock';
	import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
	import { Alert, Button, Card, EmptyState, Price } from '@shop/ui';
	import CartLines, { lineStock } from '#lib/components/CartLines.svelte';
	import { cart, checkout, session } from '#lib/state.svelte.ts';

	let checkingOut = $state(false);
	const blocked = $derived(cart.cart.items.some((line) => lineStock(line)?.blocksCheckout));

	async function startCheckout() {
		checkingOut = true;
		await checkout();
		checkingOut = false;
	}
</script>

<svelte:head>
	<title>Your cart · Kestrel</title>
</svelte:head>

<div class="k-container page">
	<header class="page-head">
		<h1 class="page-title k-display">Your cart</h1>
	</header>

	{#if cart.cart.items.length}
		<div class="layout">
			<section aria-label="Items in your cart">
				<CartLines />
			</section>
			<aside class="summary">
				<Card title="Order summary">
					<dl class="totals">
						<div>
							<dt>Subtotal · {cart.cart.itemCount} {cart.cart.itemCount === 1 ? 'item' : 'items'}</dt>
							<dd><Price cents={cart.cart.subtotalCents} currency={cart.cart.currency} /></dd>
						</div>
						<div>
							<dt>Shipping</dt>
							<dd class="muted">Added at checkout</dd>
						</div>
					</dl>
					{#if blocked}
						<Alert tone="warning">Some items are short on stock. Adjust them to check out.</Alert>
					{/if}
					{#snippet footer()}
						<div class="checkout">
							<Button size="lg" full loading={checkingOut} disabled={blocked || cart.syncing} onclick={startCheckout}>
								<Lock size={16} aria-hidden="true" /> Checkout
							</Button>
							<p class="note">
								{session.user ? 'You’ll pay on Stripe’s secure checkout page.' : 'You’ll sign in first, then pay on Stripe’s secure checkout page.'}
							</p>
						</div>
					{/snippet}
				</Card>
			</aside>
		</div>
	{:else}
		<EmptyState icon={ShoppingBag} title="Your cart is empty" description="Find something you’ll use every day.">
			{#snippet actions()}<Button href="/shop">Start shopping</Button>{/snippet}
		</EmptyState>
	{/if}
</div>

<style>
	.layout {
		display: grid;
		gap: var(--space-10);
	}
	.totals {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
		margin-bottom: var(--space-4);
		font-size: var(--text-sm);
	}
	.totals div {
		display: flex;
		justify-content: space-between;
		gap: var(--space-4);
	}
	.totals dd {
		font-weight: var(--weight-medium);
	}
	.checkout {
		display: flex;
		flex-direction: column;
		width: 100%;
	}
	.note {
		margin-top: var(--space-3);
		font-size: var(--text-xs);
		color: var(--color-text-muted);
		text-align: center;
	}
	@media (min-width: 900px) {
		.layout {
			grid-template-columns: minmax(0, 1fr) 22rem;
			align-items: start;
			gap: var(--space-12);
		}
		.summary {
			position: sticky;
			top: calc(var(--site-header-h) + var(--space-6));
		}
	}
</style>
