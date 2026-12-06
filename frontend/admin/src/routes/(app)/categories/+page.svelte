<script lang="ts">
	import type { Category } from '@shop/api';
	import { Alert, Button, EmptyState, IconButton, Skeleton, toast } from '@shop/ui';
	import ChevronRight from '@lucide/svelte/icons/chevron-right';
	import Folder from '@lucide/svelte/icons/folder';
	import FolderPlus from '@lucide/svelte/icons/folder-plus';
	import FolderTree from '@lucide/svelte/icons/folder-tree';
	import Pencil from '@lucide/svelte/icons/pencil';
	import Plus from '@lucide/svelte/icons/plus';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import { api } from '#lib/api.ts';
	import { errorMessage, resource } from '#lib/resource.svelte.ts';
	import CategoryForm from '#lib/components/CategoryForm.svelte';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';

	const tree = resource(() => api.admin.categories.list());
	let collapsed = $state<Record<string, boolean>>({});

	let formOpen = $state(false);
	let editing = $state<Category | null>(null);
	let parentForNew = $state<string | null>(null);

	function openForm(category: Category | null, parentId: string | null = null) {
		editing = category;
		parentForNew = parentId;
		formOpen = true;
	}

	let deleting = $state<Category | null>(null);
	let deleteOpen = $state(false);
	let deleteBusy = $state(false);
	let deleteError = $state<string | null>(null);

	function askDelete(category: Category) {
		deleting = category;
		deleteError = null;
		deleteOpen = true;
	}

	async function confirmDelete() {
		if (!deleting) return;
		deleteBusy = true;
		try {
			await api.admin.categories.delete(deleting.id);
			toast.success('Category deleted', deleting.name);
			deleteOpen = false;
			tree.reload();
		} catch (e) {
			// A 409 (code 4004) explains that products or subcategories still use it.
			deleteError = errorMessage(e);
		} finally {
			deleteBusy = false;
		}
	}
</script>

<PageHeader title="Categories" description="Top-level categories and their subcategories, in the order the store shows them.">
	{#snippet actions()}
		<Button onclick={() => openForm(null)}><Plus size={16} aria-hidden="true" />New category</Button>
	{/snippet}
</PageHeader>

{#snippet row(category: Category, depth: number)}
	<div class={['row', { child: depth > 0 }]}>
		<div class="name-cell">
			{#if depth === 0}
				<button
					type="button"
					class="toggle"
					aria-expanded={!collapsed[category.id]}
					aria-label="{collapsed[category.id] ? 'Expand' : 'Collapse'} {category.name}"
					disabled={!category.children.length}
					onclick={() => (collapsed[category.id] = !collapsed[category.id])}
				>
					<ChevronRight size={16} aria-hidden="true" />
				</button>
			{/if}
			<div class="thumb">
				{#if category.imageUrl}<img src={category.imageUrl} alt="" />{:else}<Folder size={16} aria-hidden="true" />{/if}
			</div>
			<div class="names">
				<span class="name">{category.name}</span>
				<span class="subtle mono">{category.slug}</span>
			</div>
		</div>
		<span class="cell num muted">{category.productCount}</span>
		<span class="cell num muted">{category.position}</span>
		<div class="actions">
			{#if depth === 0}
				<IconButton icon={FolderPlus} size="sm" label="Add a subcategory to {category.name}" onclick={() => openForm(null, category.id)} />
			{/if}
			<IconButton icon={Pencil} size="sm" label="Edit {category.name}" onclick={() => openForm(category)} />
			<IconButton icon={Trash2} size="sm" label="Delete {category.name}" onclick={() => askDelete(category)} />
		</div>
	</div>
{/snippet}

{#if tree.error}
	<Alert tone="danger" title="Couldn’t load categories">
		{tree.error}
		{#snippet actions()}<Button size="sm" variant="secondary" onclick={tree.reload}>Try again</Button>{/snippet}
	</Alert>
{:else if !tree.data}
	<Skeleton height="24rem" radius="xl" />
{:else if !tree.data.length}
	<EmptyState icon={FolderTree} title="No categories yet" description="Products need a category, so start here.">
		{#snippet actions()}<Button onclick={() => openForm(null)}>New category</Button>{/snippet}
	</EmptyState>
{:else}
	<div class="tree">
		<div class="row head" aria-hidden="true">
			<span>Name</span>
			<span class="cell">Products</span>
			<span class="cell">Position</span>
			<span></span>
		</div>
		<ul role="list" aria-label="Categories">
			{#each tree.data as category (category.id)}
				<li>
					{@render row(category, 0)}
					{#if category.children.length && !collapsed[category.id]}
						<ul role="list" aria-label="Subcategories of {category.name}">
							{#each category.children as child (child.id)}
								<li>{@render row(child, 1)}</li>
							{/each}
						</ul>
					{/if}
				</li>
			{/each}
		</ul>
	</div>
{/if}

<CategoryForm bind:open={formOpen} category={editing} parentId={parentForNew} tree={tree.data ?? []} onsaved={tree.reload} />

<ConfirmDialog
	bind:open={deleteOpen}
	title="Delete {deleting?.name ?? 'category'}?"
	description="Only an empty category can be deleted: one with no products and no subcategories."
	confirmLabel="Delete category"
	danger
	busy={deleteBusy}
	error={deleteError}
	onconfirm={confirmDelete}
/>

<style>
	.tree {
		overflow: hidden;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		background: var(--color-surface);
		box-shadow: var(--shadow-sm);
		font-size: var(--text-sm);
	}
	.row {
		display: grid;
		grid-template-columns: minmax(0, 1fr) 9rem 6rem 7.5rem;
		align-items: center;
		gap: var(--space-3);
		min-height: 3.25rem;
		padding: var(--space-1-5) var(--space-4);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.head {
		min-height: 2.5rem;
		border-bottom-color: var(--color-border);
		background: var(--color-surface-muted);
		color: var(--color-text-muted);
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
	}
	.tree > ul > li:last-child > .row:last-child,
	.tree > ul > li:last-child li:last-child > .row {
		border-bottom: none;
	}
	.row:hover:not(.head) {
		background: var(--color-surface-muted);
	}
	.name-cell {
		display: flex;
		align-items: center;
		gap: var(--space-3);
		min-width: 0;
	}
	/* A subcategory sits under its parent, past the parent's toggle, with a tree line. */
	.child .name-cell {
		position: relative;
		padding-left: 2.75rem;
	}
	.child .name-cell::before {
		content: '';
		position: absolute;
		left: 0.75rem;
		top: -1.1rem;
		width: 1.25rem;
		height: 2.1rem;
		border-left: 1px solid var(--color-border-strong);
		border-bottom: 1px solid var(--color-border-strong);
		border-bottom-left-radius: var(--radius-sm);
	}
	.toggle {
		display: grid;
		place-items: center;
		width: 1.75rem;
		height: 1.75rem;
		border-radius: var(--radius-sm);
		color: var(--color-text-muted);
	}
	.toggle :global(svg) {
		transition: rotate var(--duration-fast) var(--ease-out);
	}
	.toggle[aria-expanded='true'] :global(svg) {
		rotate: 90deg;
	}
	.toggle:hover:not(:disabled) {
		background: var(--color-fill-hover);
	}
	.toggle:disabled {
		visibility: hidden;
	}
	.thumb {
		display: grid;
		place-items: center;
		flex: none;
		color: var(--color-text-subtle);
		width: 2.25rem;
		height: 2.25rem;
		overflow: hidden;
		border-radius: var(--radius-sm);
		background: var(--color-surface-sunken);
	}
	.thumb img {
		width: 100%;
		height: 100%;
		object-fit: cover;
	}
	.names {
		display: grid;
		min-width: 0;
		line-height: 1.3;
	}
	.name {
		font-weight: var(--weight-medium);
	}
	.cell {
		text-align: end;
	}
	.actions {
		display: flex;
		justify-content: flex-end;
		gap: var(--space-0-5);
	}
</style>
