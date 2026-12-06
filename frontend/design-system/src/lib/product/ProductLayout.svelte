<script lang="ts">
	import type { Component } from 'svelte';
	import type { Block, ProductDetail, ProductSummary } from '@shop/api';
	import { blockComponents } from './blocks';
	import type { ProductLayoutContext } from './types';

	type Props = {
		/** Its `layout` decides which blocks render. The admin preview passes a draft layout here. */
		product: ProductDetail;
		related: ProductSummary[];
		inWishlist: boolean;
		/** May return a promise; the buy box shows a spinner until it settles. */
		onAddToCart: (quantity: number) => unknown;
		onToggleWishlist: () => unknown;
		/** Link for related product cards. */
		productHref?: (product: ProductSummary) => string;
		class?: string;
	};

	let {
		product,
		related,
		inWishlist,
		onAddToCart,
		onToggleWishlist,
		productHref = (p) => `/products/${p.slug}`,
		class: className
	}: Props = $props();

	const ctx: ProductLayoutContext = $derived({
		product,
		related,
		inWishlist,
		onAddToCart,
		onToggleWishlist,
		productHref
	});

	// Layouts come from the API, so a type this build doesn't know yet is skipped instead of crashing.
	const known = (block: Block) => Object.hasOwn(blockComponents, block.type);
	type AnyBlock = Component<{ props: Block['props']; ctx: ProductLayoutContext }>;
</script>

<div class={['product-layout', className]}>
	<div class="grid">
		{#each product.layout.blocks.filter(known) as block (block.id)}
			{@const BlockComponent = blockComponents[block.type] as AnyBlock}
			<div
				class={['cell', block.width === 'half' ? 'half' : 'full']}
				data-block-id={block.id}
				data-block-type={block.type}
			>
				<BlockComponent props={block.props} {ctx} />
			</div>
		{/each}
	</div>
</div>

<style>
	.product-layout {
		container-type: inline-size;
	}
	.grid {
		display: grid;
		grid-template-columns: repeat(12, minmax(0, 1fr));
		row-gap: var(--space-12);
	}
	.cell {
		grid-column: span 12;
		min-width: 0;
	}
	/* A container query, so the admin preview matches its own width rather than the window's.
	   The column gap only applies here: 11 gaps would otherwise force a wide minimum width. */
	@container (min-width: 900px) {
		.grid {
			column-gap: var(--space-12);
		}
		.half {
			grid-column: span 6;
		}
	}
</style>
