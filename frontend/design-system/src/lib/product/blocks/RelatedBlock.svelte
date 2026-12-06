<script lang="ts">
	import ProductCard from '../ProductCard.svelte';
	import BlockTitle from './BlockTitle.svelte';
	import type { BlockComponentProps } from '../types';

	let { props, ctx }: BlockComponentProps<'related'> = $props();
	const items = $derived(ctx.related.slice(0, props.limit));
</script>

{#if items.length}
	<section>
		<BlockTitle title={props.title || 'You might also like'} />
		<div class="grid">
			{#each items as product (product.id)}
				<ProductCard {product} href={ctx.productHref(product)} />
			{/each}
		</div>
	</section>
{/if}

<style>
	.grid {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-8) var(--space-4);
	}
	@container (min-width: 700px) {
		.grid {
			grid-template-columns: repeat(4, minmax(0, 1fr));
			gap: var(--space-10) var(--space-5);
		}
	}
</style>
