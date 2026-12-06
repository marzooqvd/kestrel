<script lang="ts">
	import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
	import { Button, Drawer, EmptyState, Price } from '@shop/ui';
	import { cart, checkout, ui } from '#lib/state.svelte.ts';
	import CartLines, { lineStock } from './CartLines.svelte';

	let checkingOut = $state(false);
	const blocked = $derived(cart.cart.items.some((line) => lineStock(line)?.blocksCheckout));
	const count = $derived(cart.cart.itemCount);

	async function startCheckout() {
		checkingOut = true;
		await checkout();
		checkingOut = false;
	}
</script>

{#snippet footer()}
	<div class="footer">
		<p class="subtotal">
			<span>Subtotal</span>
			<Price cents={cart.cart.subtotalCents} currency={cart.cart.currency} size="lg" />
		</p>
		<p class="note">Shipping is added at checkout.</p>
		<div class="buttons">
			<Button variant="secondary" size="lg" href="/cart" onclick={() => (ui.cartOpen = false)}>View cart</Button>
			<Button size="lg" full loading={checkingOut} disabled={blocked || cart.syncing} onclick={startCheckout}>
				Checkout
			</Button>
		</div>
	</div>
{/snippet}

<Drawer
	bind:open={ui.cartOpen}
	title="Your cart"
	description={count ? `${count} item${count === 1 ? '' : 's'}` : undefined}
	footer={count ? footer : undefined}
>
	{#if count}
		<CartLines compact />
	{:else}
		<EmptyState icon={ShoppingBag} title="Your cart is empty" description="Find something you'll use every day.">
			{#snippet actions()}
				<Button href="/shop" onclick={() => (ui.cartOpen = false)}>Start shopping</Button>
			{/snippet}
		</EmptyState>
	{/if}
</Drawer>

<style>
	.footer {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		width: 100%;
	}
	.subtotal {
		display: flex;
		justify-content: space-between;
		align-items: baseline;
		font-weight: var(--weight-medium);
	}
	.note {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.buttons {
		display: flex;
		gap: var(--space-2);
		margin-top: var(--space-2);
	}
</style>
