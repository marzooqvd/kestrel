<script lang="ts">
	import type { ProductSummary } from '@shop/api';
	import { ProductCard, Skeleton } from '@shop/ui';

	type Props = {
		/** Leave out while loading to show `skeleton` placeholder cards. */
		products?: ProductSummary[];
		skeleton?: number;
	};

	let { products, skeleton = 8 }: Props = $props();
</script>

<ul role="list" class="grid" aria-busy={!products}>
	{#if products}
		{#each products as product, i (product.id)}
			<li><ProductCard {product} href="/products/{product.slug}" loading={i < 4 ? 'eager' : 'lazy'} /></li>
		{/each}
	{:else}
		{#each { length: skeleton }, i (i)}
			<li class="placeholder">
				<Skeleton height="auto" radius="lg" class="media" />
				<Skeleton width="40%" height="0.75rem" />
				<Skeleton width="80%" />
				<Skeleton width="25%" />
			</li>
		{/each}
	{/if}
</ul>

<style>
	.grid {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-8) var(--space-4);
	}
	.placeholder {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
	}
	.placeholder :global(.media) {
		aspect-ratio: 4 / 5;
		margin-bottom: var(--space-1);
	}
	@media (min-width: 640px) {
		.grid {
			grid-template-columns: repeat(auto-fill, minmax(14rem, 1fr));
			gap: var(--space-10) var(--space-6);
		}
	}
</style>
