<script module lang="ts">
	/** First, last and the pages next to the current one, with null for a gap. A gap never hides a single page. */
	function pageWindow(page: number, totalPages: number): (number | null)[] {
		const shown = [...new Set([0, page - 1, page, page + 1, totalPages - 1])]
			.filter((p) => p >= 0 && p < totalPages)
			.sort((a, b) => a - b);
		const out: (number | null)[] = [];
		for (const p of shown) {
			const prev = out.at(-1);
			if (typeof prev === 'number' && p - prev === 2) out.push(prev + 1);
			else if (typeof prev === 'number' && p - prev > 2) out.push(null);
			out.push(p);
		}
		return out;
	}
</script>

<script lang="ts">
	import ChevronLeft from '@lucide/svelte/icons/chevron-left';
	import ChevronRight from '@lucide/svelte/icons/chevron-right';

	type Props = {
		/** Zero-based, like the API's `page`. */
		page?: number;
		totalPages: number;
		onchange?: (page: number) => void;
		class?: string;
	};

	let { page = $bindable(0), totalPages, onchange, class: className }: Props = $props();

	function go(next: number) {
		if (next < 0 || next >= totalPages || next === page) return;
		page = next;
		onchange?.(next);
	}
</script>

{#if totalPages > 1}
	<nav class={['pagination', className]} aria-label="Pagination">
		<button type="button" class="item nav" onclick={() => go(page - 1)} disabled={page === 0}>
			<ChevronLeft size={16} aria-hidden="true" />
			<span>Previous</span>
		</button>
		<ol class="pages" role="list">
			{#each pageWindow(page, totalPages) as p, i (p ?? `gap-${i}`)}
				<li>
					{#if p === null}
						<span class="gap" aria-hidden="true">…</span>
					{:else}
						<button
							type="button"
							class="item"
							aria-current={p === page ? 'page' : undefined}
							aria-label="Page {p + 1}"
							onclick={() => go(p)}>{p + 1}</button
						>
					{/if}
				</li>
			{/each}
		</ol>
		<button type="button" class="item nav" onclick={() => go(page + 1)} disabled={page >= totalPages - 1}>
			<span>Next</span>
			<ChevronRight size={16} aria-hidden="true" />
		</button>
	</nav>
{/if}

<style>
	.pagination {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-2);
	}
	.pages {
		display: flex;
		align-items: center;
		gap: var(--space-1);
		margin: 0;
	}
	.item {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		gap: var(--space-1);
		min-width: 2.25rem;
		height: 2.25rem;
		padding: 0 var(--space-2);
		border-radius: var(--radius-md);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		color: var(--color-text-muted);
		font-variant-numeric: tabular-nums;
		transition:
			background-color var(--duration-fast) var(--ease-out),
			color var(--duration-fast) var(--ease-out);
	}
	.item:hover:not(:disabled) {
		background: var(--color-fill-hover);
		color: var(--color-text);
	}
	.item[aria-current='page'] {
		background: var(--color-surface-inverse);
		color: var(--color-text-inverse);
	}
	.item:disabled {
		opacity: 0.4;
	}
	.nav {
		padding: 0 var(--space-3);
		color: var(--color-text);
	}
	.gap {
		display: inline-flex;
		justify-content: center;
		min-width: 1.5rem;
		color: var(--color-text-subtle);
	}
	@media (max-width: 599px) {
		.nav span {
			display: none;
		}
		.nav {
			padding: 0;
		}
	}
</style>
