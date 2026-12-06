<script module lang="ts">
	export type TableColumn = {
		key: string;
		label: string;
		align?: 'start' | 'center' | 'end';
		/** Any CSS width, such as '8rem' or '20%'. */
		width?: string;
	};
</script>

<script lang="ts" generics="Row">
	import type { Snippet } from 'svelte';

	type Props = {
		columns: TableColumn[];
		rows: Row[];
		/** Stable key for each row. Defaults to the row's `id`. */
		rowKey?: (row: Row) => string | number;
		/** Custom cell content. Without it a cell shows `row[column.key]`. */
		cell?: Snippet<[Row, TableColumn]>;
		/** Custom header content. Without it a header shows `column.label`. */
		head?: Snippet<[TableColumn]>;
		/** Shown in place of the body when there are no rows. */
		empty?: Snippet;
		/** Makes rows clickable, with a hover state. */
		onrowclick?: (row: Row) => void;
		caption?: string;
		/** Shorter rows for data-heavy back-office lists. */
		dense?: boolean;
		class?: string;
	};

	let {
		columns,
		rows,
		rowKey = (row) => (row as { id: string }).id,
		cell,
		head,
		empty,
		onrowclick,
		caption,
		dense = false,
		class: className
	}: Props = $props();
</script>

<div class={['wrap', { dense }, className]}>
	<table>
		{#if caption}<caption class="k-sr-only">{caption}</caption>{/if}
		<thead>
			<tr>
				{#each columns as column (column.key)}
					<th scope="col" class={column.align ?? 'start'} style:width={column.width}>
						{#if head}{@render head(column)}{:else}{column.label}{/if}
					</th>
				{/each}
			</tr>
		</thead>
		<tbody>
			{#each rows as row (rowKey(row))}
				<tr
					class:clickable={!!onrowclick}
					tabindex={onrowclick ? 0 : undefined}
					onclick={onrowclick && (() => onrowclick(row))}
					onkeydown={onrowclick && ((e) => e.key === 'Enter' && e.target === e.currentTarget && onrowclick(row))}
				>
					{#each columns as column (column.key)}
						<td class={column.align ?? 'start'}>
							{#if cell}{@render cell(row, column)}{:else}{(row as Record<string, unknown>)[column.key] ??
									''}{/if}
						</td>
					{/each}
				</tr>
			{:else}
				<tr>
					<td class="empty" colspan={columns.length}>
						{#if empty}{@render empty()}{:else}No results{/if}
					</td>
				</tr>
			{/each}
		</tbody>
	</table>
</div>

<style>
	.wrap {
		/* Positioned, so absolutely placed cell content (such as .k-sr-only text) scrolls and clips with the table. */
		position: relative;
		width: 100%;
		overflow-x: auto;
	}
	table {
		width: 100%;
		font-size: var(--text-sm);
		font-variant-numeric: tabular-nums;
	}
	th {
		height: 2.5rem;
		padding: 0 var(--space-4);
		border-bottom: 1px solid var(--color-border);
		background: var(--color-surface-muted);
		color: var(--color-text-muted);
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		letter-spacing: 0.01em;
		white-space: nowrap;
	}
	td {
		height: 3.5rem;
		padding: var(--space-2) var(--space-4);
		border-bottom: 1px solid var(--color-border-subtle);
		vertical-align: middle;
	}
	.dense td {
		height: 2.875rem;
		padding-block: var(--space-1-5);
	}
	tbody tr:last-child td {
		border-bottom: 0;
	}
	.start {
		text-align: start;
	}
	.center {
		text-align: center;
	}
	.end {
		text-align: end;
	}
	tr {
		transition: background-color var(--duration-fast) var(--ease-out);
	}
	.clickable {
		cursor: pointer;
	}
	.clickable:hover {
		background: var(--color-surface-muted);
	}
	.clickable:focus-visible {
		box-shadow: inset 0 0 0 2px var(--color-focus);
	}
	.empty {
		height: auto;
		padding: var(--space-10) var(--space-4);
		text-align: center;
		color: var(--color-text-muted);
	}
</style>
