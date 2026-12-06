<script lang="ts">
	import type { Snippet } from 'svelte';
	import { tick } from 'svelte';
	import type { BlockType, Layout, ProductDetail, ProductSummary } from '@shop/api';
	import { Alert, IconButton } from '@shop/ui';
	import ChevronDown from '@lucide/svelte/icons/chevron-down';
	import ChevronUp from '@lucide/svelte/icons/chevron-up';
	import Columns2 from '@lucide/svelte/icons/columns-2';
	import GripVertical from '@lucide/svelte/icons/grip-vertical';
	import RectangleHorizontal from '@lucide/svelte/icons/rectangle-horizontal';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import {
		addBlock,
		blockCatalog,
		blockSummary,
		blockTypes,
		MAX_BLOCKS,
		moveBlock,
		removeBlock,
		toggleWidth,
		validateLayout
	} from '#lib/layout-editor.ts';
	import BlockPropsEditor from './BlockPropsEditor.svelte';
	import LayoutPreview from './LayoutPreview.svelte';

	type Props = {
		layout: Layout;
		/** The product the preview renders the layout with. */
		product: ProductDetail | null;
		related: ProductSummary[];
		/** Errors from the last save, shown above the block list. */
		serverErrors?: string[];
		previewTools?: Snippet;
	};
	let { layout = $bindable(), product, related, serverErrors = [], previewTools }: Props = $props();

	const uid = $props.id();
	let selectedId = $state<string | null>(null);
	let announcement = $state('');
	let dragFrom = $state<number | null>(null);
	let dropAt = $state<number | null>(null);

	const problems = $derived(validateLayout(layout));
	const full = $derived(layout.blocks.length >= MAX_BLOCKS);
	const label = (type: BlockType) => blockCatalog[type]?.label ?? type;

	async function add(type: BlockType) {
		const at = layout.blocks.findIndex((b) => b.id === selectedId);
		const result = addBlock(layout, type, at < 0 ? layout.blocks.length : at + 1);
		layout = result.layout;
		selectedId = result.id;
		announcement = `Added ${label(type)}.`;
		await tick();
		document.getElementById(`${uid}-${result.id}`)?.focus();
	}

	async function move(from: number, to: number, via?: 'up' | 'down') {
		const block = layout.blocks[from];
		const next = moveBlock(layout, from, to);
		if (!block || next === layout) return;
		layout = next;
		announcement = `Moved ${label(block.type)} to position ${to + 1} of ${layout.blocks.length}.`;
		if (!via) return;
		// The pressed button may now be disabled at either end; keep focus on a live control of the same block.
		await tick();
		const same = document.getElementById(`${uid}-${block.id}-${via}`) as HTMLButtonElement | null;
		const other = document.getElementById(`${uid}-${block.id}-${via === 'up' ? 'down' : 'up'}`);
		(same && !same.disabled ? same : other)?.focus();
	}

	function remove(index: number) {
		const block = layout.blocks[index]!;
		layout = removeBlock(layout, block.id);
		if (selectedId === block.id) selectedId = null;
		announcement = `Deleted ${label(block.type)}.`;
		const neighbour = layout.blocks[Math.min(index, layout.blocks.length - 1)];
		tick().then(() => document.getElementById(neighbour ? `${uid}-${neighbour.id}` : `${uid}-palette`)?.focus());
	}

	function ondragover(event: DragEvent, index: number) {
		if (dragFrom === null) return;
		event.preventDefault();
		const rect = (event.currentTarget as HTMLElement).getBoundingClientRect();
		dropAt = event.clientY < rect.top + rect.height / 2 ? index : index + 1;
	}

	function ondrop(event: DragEvent) {
		event.preventDefault();
		if (dragFrom !== null && dropAt !== null) move(dragFrom, dropAt > dragFrom ? dropAt - 1 : dropAt);
		dragFrom = dropAt = null;
	}
</script>

<div class="editor">
	<div class="panel">
		<section class="card" aria-labelledby="{uid}-palette">
			<header class="card-head">
				<h2 id="{uid}-palette" tabindex="-1">Add a block</h2>
				<span class={['count', { over: layout.blocks.length > MAX_BLOCKS }]}>{layout.blocks.length} / {MAX_BLOCKS}</span>
			</header>
			<div class="palette">
				{#each blockTypes as type (type)}
					{@const entry = blockCatalog[type]}
					<button type="button" class="palette-item" disabled={full} title={entry.description} onclick={() => add(type)}>
						<entry.icon size={16} aria-hidden="true" />
						<span>{entry.label}</span>
					</button>
				{/each}
			</div>
			{#if full}<p class="subtle">A layout holds up to {MAX_BLOCKS} blocks. Delete one to add another.</p>{/if}
		</section>

		{#if serverErrors.length || problems.length}
			<Alert tone="danger" title={serverErrors.length ? 'The layout wasn’t saved' : 'Fix before saving'}>
				<ul class="problems">
					{#each [...serverErrors, ...problems] as problem, i (i)}<li>{problem}</li>{/each}
				</ul>
			</Alert>
		{/if}

		<section class="card" aria-labelledby="{uid}-blocks">
			<header class="card-head">
				<h2 id="{uid}-blocks">Blocks</h2>
				<span class="subtle">Drag, or use the arrows, to reorder</span>
			</header>
			{#if layout.blocks.length}
				<ol class="blocks" role="list">
					{#each layout.blocks as block, i (block.id)}
						{@const entry = blockCatalog[block.type]}
						{@const selected = selectedId === block.id}
						<li
							class={['block', { selected, dragging: dragFrom === i, 'drop-before': dropAt === i && dragFrom !== null, 'drop-after': dropAt === i + 1 && i === layout.blocks.length - 1 }]}
							ondragover={(e) => ondragover(e, i)}
							{ondrop}
						>
							<div
								class="row"
								role="presentation"
								draggable="true"
								ondragstart={(e) => {
									dragFrom = i;
									e.dataTransfer?.setData('text/plain', block.id);
									if (e.dataTransfer) e.dataTransfer.effectAllowed = 'move';
								}}
								ondragend={() => (dragFrom = dropAt = null)}
							>
								<span class="handle" aria-hidden="true"><GripVertical size={16} /></span>
								<button
									type="button"
									id="{uid}-{block.id}"
									class="select"
									aria-expanded={selected}
									aria-controls="{uid}-{block.id}-props"
									onclick={() => (selectedId = selected ? null : block.id)}
								>
									{#if entry}<entry.icon size={16} aria-hidden="true" />{/if}
									<span class="names">
										<span class="name">{label(block.type)}</span>
										<span class="summary">{blockSummary(block)}</span>
									</span>
								</button>
								<button
									type="button"
									class="width"
									aria-label="{label(block.type)} is {block.width} width. Make it {block.width === 'full' ? 'half' : 'full'} width"
									title="Toggle width"
									onclick={() => (layout = toggleWidth(layout, block.id))}
								>
									{#if block.width === 'full'}<RectangleHorizontal size={14} aria-hidden="true" />{:else}<Columns2 size={14} aria-hidden="true" />{/if}
									{block.width === 'full' ? 'Full' : 'Half'}
								</button>
								<IconButton id="{uid}-{block.id}-up" icon={ChevronUp} size="sm" label="Move {label(block.type)} up" disabled={i === 0} onclick={() => move(i, i - 1, 'up')} />
								<IconButton
									id="{uid}-{block.id}-down"
									icon={ChevronDown}
									size="sm"
									label="Move {label(block.type)} down"
									disabled={i === layout.blocks.length - 1}
									onclick={() => move(i, i + 1, 'down')}
								/>
								<IconButton icon={Trash2} size="sm" label="Delete {label(block.type)}" onclick={() => remove(i)} />
							</div>
							{#if selected}
								<div class="props" id="{uid}-{block.id}-props">
									<BlockPropsEditor bind:block={layout.blocks[i]!} />
								</div>
							{/if}
						</li>
					{/each}
				</ol>
			{:else}
				<p class="empty muted">No blocks yet. Add one from the palette above.</p>
			{/if}
		</section>
		<p class="k-sr-only" aria-live="polite">{announcement}</p>
	</div>

	<div class="preview">
		<LayoutPreview {layout} {product} {related} {selectedId} onselect={(id) => (selectedId = id)} tools={previewTools} />
	</div>
</div>

<style>
	.editor {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-4);
		align-items: start;
	}
	.preview {
		min-width: 0;
	}
	@media (min-width: 1100px) {
		.editor {
			grid-template-columns: 25rem minmax(0, 1fr);
		}
		.preview {
			position: sticky;
			top: calc(3.5rem + var(--space-4));
			display: flex;
			height: calc(100dvh - 3.5rem - var(--space-8));
		}
		.preview > :global(*) {
			flex: 1;
		}
	}
	@media (max-width: 1099px) {
		.preview {
			display: flex;
			height: 44rem;
		}
		.preview > :global(*) {
			flex: 1;
		}
	}
	.panel {
		display: grid;
		gap: var(--space-4);
		min-width: 0;
	}
	.card {
		display: grid;
		gap: var(--space-3);
		padding: var(--space-4);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		background: var(--color-surface);
		box-shadow: var(--shadow-sm);
	}
	.card-head {
		display: flex;
		align-items: baseline;
		justify-content: space-between;
		gap: var(--space-3);
	}
	h2 {
		font-size: var(--text-sm);
		font-weight: var(--weight-semibold);
	}
	.count {
		color: var(--color-text-subtle);
		font-size: var(--text-xs);
		font-variant-numeric: tabular-nums;
	}
	.count.over {
		color: var(--color-danger-text);
	}
	.palette {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-2);
	}
	.palette-item {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		height: 2.25rem;
		padding: 0 var(--space-2-5);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-md);
		color: var(--color-text);
		font-size: var(--text-sm);
		text-align: start;
		transition:
			background-color var(--duration-fast) var(--ease-out),
			border-color var(--duration-fast) var(--ease-out);
	}
	.palette-item :global(svg) {
		flex: none;
		color: var(--color-accent);
	}
	.palette-item:hover:not(:disabled) {
		border-color: var(--color-accent-border);
		background: var(--color-accent-subtle);
	}
	.palette-item:disabled {
		color: var(--color-text-disabled);
	}
	.palette-item:disabled :global(svg) {
		color: inherit;
	}
	.problems {
		margin: 0;
		padding-left: var(--space-4);
	}
	.blocks {
		display: grid;
		gap: var(--space-1-5);
	}
	.block {
		position: relative;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		transition:
			border-color var(--duration-fast) var(--ease-out),
			box-shadow var(--duration-fast) var(--ease-out);
	}
	.block.selected {
		border-color: var(--color-accent-border);
		box-shadow: 0 0 0 3px var(--color-accent-subtle);
	}
	.block.dragging {
		opacity: 0.45;
	}
	.block.drop-before::before,
	.block.drop-after::after {
		content: '';
		position: absolute;
		left: 0;
		right: 0;
		height: 2px;
		border-radius: 1px;
		background: var(--color-accent);
	}
	.block.drop-before::before {
		top: -5px;
	}
	.block.drop-after::after {
		bottom: -5px;
	}
	.row {
		display: flex;
		align-items: center;
		gap: var(--space-1);
		min-height: 3rem;
		padding: 0 var(--space-1-5) 0 var(--space-1);
	}
	.handle {
		display: grid;
		place-items: center;
		width: 1.25rem;
		color: var(--color-text-subtle);
		cursor: grab;
	}
	.select {
		display: flex;
		flex: 1;
		align-items: center;
		gap: var(--space-2-5);
		min-width: 0;
		padding: var(--space-1-5);
		border-radius: var(--radius-sm);
		text-align: start;
	}
	.select > :global(svg) {
		flex: none;
		color: var(--color-text-muted);
	}
	.names {
		display: grid;
		min-width: 0;
		line-height: 1.3;
	}
	.name {
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.summary {
		overflow: hidden;
		color: var(--color-text-subtle);
		font-size: var(--text-xs);
		text-overflow: ellipsis;
		white-space: nowrap;
	}
	.width {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		height: 1.625rem;
		padding: 0 var(--space-1-5);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-sm);
		color: var(--color-text-muted);
		font-size: var(--text-2xs);
		font-weight: var(--weight-medium);
	}
	.width:hover {
		border-color: var(--color-border-hover);
		color: var(--color-text);
	}
	.props {
		padding: var(--space-3) var(--space-4) var(--space-4);
		border-top: 1px solid var(--color-border-subtle);
	}
	.empty {
		padding: var(--space-6) 0;
		font-size: var(--text-sm);
		text-align: center;
	}
</style>
