<script lang="ts">
	import type { ProductSummary } from '@shop/api';
	import Badge from '../components/Badge.svelte';
	import Price from '../components/Price.svelte';
	import ProductImage from './ProductImage.svelte';
	import { stockStatus } from './stock';

	type Props = {
		product: ProductSummary;
		/** Without an href the card is static, for previews. */
		href?: string;
		loading?: 'lazy' | 'eager';
		class?: string;
	};

	let { product, href, loading = 'lazy', class: className }: Props = $props();
	const stock = $derived(stockStatus(product.stock));
</script>

<svelte:element this={href ? 'a' : 'div'} {href} class={['card', { link: !!href }, className]}>
	<div class="media">
		<ProductImage src={product.imageUrl} alt={product.name} {loading} />
		{#if stock.tone !== 'success'}
			<span class="badge"><Badge tone={stock.tone} size="sm">{stock.label}</Badge></span>
		{/if}
	</div>
	<div class="info">
		<p class="meta">{product.subcategory?.name ?? product.category.name}</p>
		<h3 class="name">{product.name}</h3>
		<Price cents={product.priceCents} currency={product.currency} class="price" />
	</div>
</svelte:element>

<style>
	.card {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
		min-width: 0;
		color: inherit;
		text-decoration: none;
		border-radius: var(--radius-lg);
	}
	.media {
		position: relative;
	}
	.link:hover .media :global(img) {
		transform: scale(1.035);
	}
	.badge {
		position: absolute;
		top: var(--space-3);
		left: var(--space-3);
	}
	.info {
		display: flex;
		flex-direction: column;
		gap: var(--space-0-5);
		padding-inline: var(--space-0-5);
	}
	.meta {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.name {
		font-size: var(--text-md);
		font-weight: var(--weight-medium);
		line-height: var(--leading-snug);
		letter-spacing: var(--tracking-snug);
		display: -webkit-box;
		-webkit-line-clamp: 2;
		line-clamp: 2;
		-webkit-box-orient: vertical;
		overflow: hidden;
	}
	.link:hover .name {
		text-decoration: underline;
		text-decoration-color: var(--color-border-hover);
		text-underline-offset: 0.2em;
	}
	.info :global(.price) {
		margin-top: var(--space-1);
		color: var(--color-text);
	}
</style>
