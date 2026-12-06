<script lang="ts">
	import BlockTitle from './BlockTitle.svelte';
	import type { BlockComponentProps } from '../types';

	let { props, ctx }: BlockComponentProps<'specs'> = $props();
	const rows = $derived(Object.entries(ctx.product.attributes));
</script>

<section>
	<BlockTitle title={props.title || 'Specifications'} />
	{#if rows.length}
		<dl class="specs">
			{#each rows as [name, value] (name)}
				<div class="row">
					<dt>{name}</dt>
					<dd>{value}</dd>
				</div>
			{/each}
		</dl>
	{:else}
		<p class="none">No specifications listed.</p>
	{/if}
</section>

<style>
	.specs {
		border-top: 1px solid var(--color-border);
	}
	.row {
		display: grid;
		grid-template-columns: minmax(8rem, 2fr) 3fr;
		gap: var(--space-4);
		padding: var(--space-3) 0;
		border-bottom: 1px solid var(--color-border);
		font-size: var(--text-sm);
	}
	dt {
		color: var(--color-text-muted);
	}
	dd {
		margin: 0;
		color: var(--color-text);
		font-weight: var(--weight-medium);
	}
	.none {
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
</style>
