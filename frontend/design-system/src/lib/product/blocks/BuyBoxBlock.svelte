<script lang="ts">
	import Heart from '@lucide/svelte/icons/heart';
	import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
	import Button from '../../components/Button.svelte';
	import Price from '../../components/Price.svelte';
	import QuantityInput from '../../components/QuantityInput.svelte';
	import { stockStatus } from '../stock';
	import type { BlockComponentProps } from '../types';

	let { props, ctx }: BlockComponentProps<'buyBox'> = $props();

	let quantity = $state(1);
	let adding = $state(false);
	const product = $derived(ctx.product);
	const stock = $derived(stockStatus(product.stock));
	const soldOut = $derived(product.stock <= 0);

	async function addToCart() {
		adding = true;
		try {
			await ctx.onAddToCart(quantity);
		} finally {
			adding = false;
		}
	}
</script>

<div class="buybox">
	<p class="eyebrow">
		<span>{product.category.name}</span>
		{#if product.subcategory}
			<span aria-hidden="true">·</span>
			<span>{product.subcategory.name}</span>
		{/if}
	</p>
	<h1 class="name">{product.name}</h1>
	<Price cents={product.priceCents} currency={product.currency} size="xl" />

	{#if props.showStock}
		<p class={['stock', `k-tone-${stock.tone}`]}>
			<span class="dot" aria-hidden="true"></span>
			{stock.label}
		</p>
	{/if}

	<div class="actions">
		{#if !soldOut}
			<QuantityInput bind:value={quantity} max={product.stock} size="lg" />
		{/if}
		<Button size="lg" full loading={adding} disabled={soldOut} onclick={addToCart}>
			<ShoppingBag size={18} aria-hidden="true" />
			{soldOut ? 'Sold out' : 'Add to cart'}
		</Button>
	</div>

	{#if props.showWishlist}
		<Button
			variant="secondary"
			size="lg"
			full
			aria-pressed={ctx.inWishlist}
			onclick={() => ctx.onToggleWishlist()}
			class="wishlist"
		>
			<Heart
				size={18}
				aria-hidden="true"
				fill={ctx.inWishlist ? 'currentColor' : 'none'}
				class={ctx.inWishlist ? 'saved' : ''}
			/>
			{ctx.inWishlist ? 'Saved to wishlist' : 'Add to wishlist'}
		</Button>
	{/if}
</div>

<style>
	.buybox {
		position: sticky;
		top: var(--product-sticky-top, var(--space-6));
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		gap: var(--space-3);
	}
	.eyebrow {
		display: flex;
		gap: var(--space-1-5);
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-text-muted);
	}
	.name {
		font-family: var(--font-display);
		font-optical-sizing: auto;
		font-size: clamp(var(--text-3xl), 4cqi, var(--text-5xl));
		font-weight: 400;
		line-height: 1.05;
		letter-spacing: var(--tracking-tight);
	}
	.stock {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		font-size: var(--text-sm);
		color: var(--tone-text);
	}
	.dot {
		width: 7px;
		height: 7px;
		border-radius: var(--radius-full);
		background: var(--tone-solid);
		box-shadow: 0 0 0 3px var(--tone-subtle);
	}
	.actions {
		display: flex;
		gap: var(--space-3);
		width: 100%;
		margin-top: var(--space-4);
	}
	.buybox :global(.wishlist .saved) {
		color: var(--color-accent);
	}
</style>
