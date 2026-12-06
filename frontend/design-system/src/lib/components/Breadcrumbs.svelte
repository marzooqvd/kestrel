<script lang="ts">
	import ChevronRight from '@lucide/svelte/icons/chevron-right';

	type Props = {
		/** The last item is the current page and is not a link. */
		items: { label: string; href?: string }[];
		class?: string;
	};

	let { items, class: className }: Props = $props();
</script>

<nav class={['breadcrumbs', className]} aria-label="Breadcrumb">
	<ol role="list">
		{#each items as item, i (i)}
			{@const current = i === items.length - 1}
			<li>
				{#if item.href && !current}
					<a href={item.href}>{item.label}</a>
				{:else}
					<span aria-current={current ? 'page' : undefined}>{item.label}</span>
				{/if}
				{#if !current}<ChevronRight size={14} aria-hidden="true" />{/if}
			</li>
		{/each}
	</ol>
</nav>

<style>
	ol {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-1-5);
		margin: 0;
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	li {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1-5);
	}
	li :global(svg) {
		color: var(--color-text-subtle);
	}
	a {
		text-decoration: none;
		border-radius: var(--radius-xs);
		transition: color var(--duration-fast);
	}
	a:hover {
		color: var(--color-text);
	}
	[aria-current='page'] {
		color: var(--color-text);
		font-weight: var(--weight-medium);
	}
</style>
