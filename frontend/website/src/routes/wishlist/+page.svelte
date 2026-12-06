<script lang="ts">
	import Heart from '@lucide/svelte/icons/heart';
	import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
	import { Button, EmptyState, ProductCard } from '@shop/ui';
	import { onMount } from 'svelte';
	import { addToCart, toggleWishlist, wishlist } from '#lib/state.svelte.ts';

	// The list loads on sign-in; reload it here so another tab's changes show.
	onMount(() => void wishlist.load().catch(() => {}));
</script>

<svelte:head>
	<title>Wishlist · Kestrel</title>
</svelte:head>

<div class="k-container page">
	<header class="page-head">
		<h1 class="page-title k-display">Wishlist</h1>
		{#if wishlist.items.length}<p class="muted">{wishlist.items.length} saved {wishlist.items.length === 1 ? 'item' : 'items'}</p>{/if}
	</header>

	{#if wishlist.items.length}
		<ul role="list" class="grid">
			{#each wishlist.items as product (product.id)}
				<li class="item">
					<ProductCard {product} href="/products/{product.slug}" />
					<div class="actions">
						<Button size="sm" full disabled={product.stock <= 0} onclick={() => addToCart(product, 1)}>
							<ShoppingBag size={15} aria-hidden="true" />
							{product.stock > 0 ? 'Add to cart' : 'Sold out'}
						</Button>
						<Button size="sm" variant="secondary" onclick={() => toggleWishlist(product, '/wishlist')}>
							Remove<span class="k-sr-only"> {product.name}</span>
						</Button>
					</div>
				</li>
			{/each}
		</ul>
	{:else}
		<EmptyState icon={Heart} title="Nothing saved yet" description="Tap the heart on any product to keep it here for later.">
			{#snippet actions()}<Button href="/shop">Browse the shop</Button>{/snippet}
		</EmptyState>
	{/if}
</div>

<style>
	.grid {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-8) var(--space-4);
	}
	.item {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
	}
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}
	@media (min-width: 640px) {
		.grid {
			grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
			gap: var(--space-10) var(--space-6);
		}
	}
</style>
