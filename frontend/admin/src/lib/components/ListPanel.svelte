<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { Page } from '@shop/api';
	import { Alert, Button, Pagination, Skeleton } from '@shop/ui';

	type Props = {
		/** The current page; undefined while the first load is in flight. */
		data: Page<unknown> | undefined;
		loading: boolean;
		error: string | null;
		onretry: () => void;
		onpage: (page: number) => void;
		/** Filters above the table. */
		toolbar?: Snippet;
		children: Snippet;
	};

	let { data, loading, error, onretry, onpage, toolbar, children }: Props = $props();

	const from = $derived(data ? data.page * data.size + 1 : 0);
	const to = $derived(data ? data.page * data.size + data.content.length : 0);
</script>

<section class="panel">
	{#if toolbar}<div class="toolbar">{@render toolbar()}</div>{/if}
	{#if error}
		<div class="message">
			<Alert tone="danger" title="Couldn’t load this list">
				{error}
				{#snippet actions()}<Button size="sm" variant="secondary" onclick={onretry}>Try again</Button>{/snippet}
			</Alert>
		</div>
	{:else if !data}
		<div class="skeleton" aria-busy="true">
			{#each { length: 6 }, i (i)}<Skeleton height="2.25rem" />{/each}
		</div>
	{:else}
		<div class={['body', { stale: loading }]} aria-busy={loading}>{@render children()}</div>
		{#if data.totalElements > 0}
			<footer class="footer">
				<span class="muted num">{from}–{to} of {data.totalElements}</span>
				{#if data.totalPages > 1}<Pagination page={data.page} totalPages={data.totalPages} onchange={onpage} />{/if}
			</footer>
		{/if}
	{/if}
</section>

<style>
	.panel {
		overflow: hidden;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		background: var(--color-surface);
		box-shadow: var(--shadow-sm);
	}
	.toolbar {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-3) var(--space-4);
		border-bottom: 1px solid var(--color-border);
	}
	.message {
		padding: var(--space-4);
	}
	.skeleton {
		display: grid;
		gap: var(--space-3);
		padding: var(--space-4);
	}
	.body {
		transition: opacity var(--duration-fast) var(--ease-out);
	}
	.stale {
		opacity: 0.55;
	}
	.footer {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-3);
		padding: var(--space-3) var(--space-4);
		border-top: 1px solid var(--color-border-subtle);
		font-size: var(--text-sm);
	}
</style>
