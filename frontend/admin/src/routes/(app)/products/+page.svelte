<script lang="ts">
	import type { AdminProduct, ProductSort } from '@shop/api';
	import { Badge, Button, EmptyState, IconButton, ProductImage, Select, Table, formatMoney, stockStatus, toast } from '@shop/ui';
	import PackageSearch from '@lucide/svelte/icons/package-search';
	import Plus from '@lucide/svelte/icons/plus';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api.ts';
	import { categoryOptions } from '#lib/categories.ts';
	import { formatDate } from '#lib/format.ts';
	import { errorMessage, resource, withParams } from '#lib/resource.svelte.ts';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import ListPanel from '#lib/components/ListPanel.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import SearchInput from '#lib/components/SearchInput.svelte';

	const params = $derived(page.url.searchParams);
	const products = resource(() =>
		api.admin.products.list({
			q: params.get('q') ?? undefined,
			category: params.get('category') ?? undefined,
			active: params.has('active') ? params.get('active') === 'true' : undefined,
			sort: (params.get('sort') as ProductSort | null) ?? undefined,
			page: Number(params.get('page') ?? 0),
			size: 20
		})
	);
	const categories = resource(() => api.admin.categories.list());

	const filter = (updates: Record<string, string | number | null>) =>
		goto(withParams(page.url, { page: null, ...updates }), { reset: false, replace: true });

	const columns = [
		{ key: 'name', label: 'Product' },
		{ key: 'category', label: 'Category' },
		{ key: 'price', label: 'Price', align: 'end' as const },
		{ key: 'stock', label: 'Stock', align: 'end' as const },
		{ key: 'status', label: 'Status' },
		{ key: 'updated', label: 'Updated' },
		{ key: 'actions', label: 'Actions', width: '3.5rem' }
	];

	let deleting = $state<AdminProduct | null>(null);
	let deleteOpen = $state(false);
	let deleteBusy = $state(false);
	let deleteError = $state<string | null>(null);

	function askDelete(product: AdminProduct) {
		deleting = product;
		deleteError = null;
		deleteOpen = true;
	}

	async function confirmDelete() {
		if (!deleting) return;
		deleteBusy = true;
		try {
			await api.admin.products.delete(deleting.id);
			toast.success('Product deleted', deleting.name);
			deleteOpen = false;
			products.reload();
		} catch (e) {
			deleteError = errorMessage(e);
		} finally {
			deleteBusy = false;
		}
	}
</script>

<PageHeader title="Products" description="Everything in the catalog, including inactive products.">
	{#snippet actions()}
		<Button href="/products/new"><Plus size={16} aria-hidden="true" />New product</Button>
	{/snippet}
</PageHeader>

<ListPanel
	data={products.data}
	loading={products.loading}
	error={products.error}
	onretry={products.reload}
	onpage={(p) => goto(withParams(page.url, { page: p || null }), { reset: false })}
>
	{#snippet toolbar()}
		<SearchInput label="Search products" placeholder="Search by name" value={params.get('q') ?? ''} onsearch={(q) => filter({ q })} />
		<Select
			size="sm"
			aria-label="Category"
			value={params.get('category') ?? ''}
			options={[{ value: '', label: 'All categories' }, ...categoryOptions(categories.data ?? [])]}
			onchange={(e) => filter({ category: e.currentTarget.value })}
		/>
		<Select
			size="sm"
			aria-label="Status"
			value={params.get('active') ?? ''}
			options={[
				{ value: '', label: 'Any status' },
				{ value: 'true', label: 'Active' },
				{ value: 'false', label: 'Inactive' }
			]}
			onchange={(e) => filter({ active: e.currentTarget.value })}
		/>
		<Select
			size="sm"
			aria-label="Sort"
			value={params.get('sort') ?? 'newest'}
			options={[
				{ value: 'newest', label: 'Newest first' },
				{ value: 'name_asc', label: 'Name A–Z' },
				{ value: 'price_asc', label: 'Price, low to high' },
				{ value: 'price_desc', label: 'Price, high to low' }
			]}
			onchange={(e) => filter({ sort: e.currentTarget.value === 'newest' ? null : e.currentTarget.value })}
		/>
	{/snippet}

	<Table dense {columns} rows={products.data?.content ?? []} caption="Products">
		{#snippet head(column)}
			{#if column.key === 'actions'}<span class="k-sr-only">Actions</span>{:else}{column.label}{/if}
		{/snippet}
		{#snippet cell(product: AdminProduct, column)}
			{#if column.key === 'name'}
				<div class="product">
					<ProductImage src={product.imageUrl} alt="" ratio="1" class="thumb" />
					<div class="names">
						<a class="row-link" href="/products/{product.id}">{product.name}</a>
						<span class="subtle mono">{product.slug}</span>
					</div>
				</div>
			{:else if column.key === 'category'}
				<span class="muted">{product.category.name}{product.subcategory ? ` › ${product.subcategory.name}` : ''}</span>
			{:else if column.key === 'price'}
				<span class="num">{formatMoney(product.priceCents, product.currency)}</span>
			{:else if column.key === 'stock'}
				{@const stock = stockStatus(product.stock)}
				{#if product.stock > 5}
					<span class="num">{product.stock}</span>
				{:else}
					<Badge tone={stock.tone} size="sm">{product.stock === 0 ? 'Sold out' : `${product.stock} left`}</Badge>
				{/if}
			{:else if column.key === 'status'}
				<Badge tone={product.active ? 'success' : 'neutral'} dot size="sm">{product.active ? 'Active' : 'Inactive'}</Badge>
			{:else if column.key === 'updated'}
				<span class="muted nowrap">{formatDate(product.updatedAt)}</span>
			{:else}
				<IconButton icon={Trash2} label="Delete {product.name}" size="sm" onclick={() => askDelete(product)} />
			{/if}
		{/snippet}
		{#snippet empty()}
			<EmptyState
				icon={PackageSearch}
				title="No products match"
				description="Try another search or clear the filters."
			/>
		{/snippet}
	</Table>
</ListPanel>

<ConfirmDialog
	bind:open={deleteOpen}
	title="Delete {deleting?.name ?? 'product'}?"
	description="It disappears from the store and from this list. Past orders keep their line items."
	confirmLabel="Delete product"
	danger
	busy={deleteBusy}
	error={deleteError}
	onconfirm={confirmDelete}
/>

<style>
	.product {
		display: flex;
		align-items: center;
		gap: var(--space-3);
		min-width: 14rem;
	}
	.product :global(.thumb) {
		flex: none;
		width: 2.25rem;
		border-radius: var(--radius-sm);
	}
	.names {
		display: grid;
		min-width: 0;
		line-height: 1.3;
	}
</style>
