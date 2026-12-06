<script lang="ts">
	import SearchX from '@lucide/svelte/icons/search-x';
	import SlidersHorizontal from '@lucide/svelte/icons/sliders-horizontal';
	import type { ProductSort } from '@shop/api';
	import { Alert, Breadcrumbs, Button, Drawer, EmptyState, Field, Pagination, Select } from '@shop/ui';
	import { goto, invalidateAll } from '$app/navigation';
	import FilterPanel from '#lib/components/FilterPanel.svelte';
	import ProductGrid from '#lib/components/ProductGrid.svelte';
	import { errorMessage } from '#lib/api.ts';
	import { filtersHref, hasNarrowing, sortOptions, withFilters, type CatalogFilters } from '#lib/filters.ts';

	let { data } = $props();

	const filters = $derived(data.filters);
	const title = $derived(
		data.subcategory?.name ?? data.category?.name ?? (filters.q ? `Results for “${filters.q}”` : 'All products')
	);
	const narrowing = $derived(
		[filters.q !== '', filters.minPrice !== null || filters.maxPrice !== null, filters.inStock].filter(Boolean).length
	);
	const crumbs = $derived([
		{ label: 'Home', href: '/' },
		{ label: 'Shop', href: '/shop' },
		...(data.category ? [{ label: data.category.name, href: `/shop/${data.category.slug}` }] : []),
		...(data.subcategory ? [{ label: data.subcategory.name }] : [])
	]); // Breadcrumbs shows the last one as the current page
	let filtersOpen = $state(false);

	function update(patch: Partial<CatalogFilters>) {
		goto(filtersHref(withFilters(filters, patch)), { reset: false });
	}
</script>

<svelte:head>
	<title>{title} · Kestrel</title>
</svelte:head>

<div class="k-container page">
	<Breadcrumbs items={crumbs} />
	<header class="page-head head">
		<h1 class="page-title k-display">{title}</h1>
		{#if (data.subcategory ?? data.category)?.description}
			<p class="muted description">{(data.subcategory ?? data.category)?.description}</p>
		{/if}
	</header>

	<div class="layout">
		<aside class="sidebar" aria-label="Filters">
			<FilterPanel {filters} categories={data.categories} onchange={update} />
		</aside>

		<section class="results" aria-label="Products">
			<div class="toolbar">
				<p class="count" aria-live="polite">
					{#await data.products}
						Loading products…
					{:then result}
						{result.totalElements} {result.totalElements === 1 ? 'product' : 'products'}
					{:catch}
						&nbsp;
					{/await}
				</p>
				<div class="tools">
					<span class="filters-button">
						<Button variant="secondary" onclick={() => (filtersOpen = true)}>
							<SlidersHorizontal size={16} aria-hidden="true" />
							Filters{narrowing ? ` (${narrowing})` : ''}
						</Button>
					</span>
					<Field label="Sort by" hideLabel>
						<Select
							options={sortOptions}
							value={filters.sort}
							onchange={(e) => update({ sort: e.currentTarget.value as ProductSort })}
						/>
					</Field>
				</div>
			</div>

			{#await data.products}
				<ProductGrid skeleton={8} />
			{:then result}
				{#if result.content.length}
					<ProductGrid products={result.content} />
					<div class="pages">
						<Pagination
							page={result.page}
							totalPages={result.totalPages}
							onchange={(page) => goto(filtersHref({ ...filters, page }))}
						/>
					</div>
				{:else}
					<EmptyState
						icon={SearchX}
						title="No products match"
						description={hasNarrowing(filters)
							? 'Try a wider price range, or include items that are out of stock.'
							: 'Nothing is listed here yet. Have a look around the rest of the shop.'}
					>
						{#snippet actions()}
							{#if hasNarrowing(filters)}
								<Button
									variant="secondary"
									href={filtersHref(withFilters(filters, { q: '', minPrice: null, maxPrice: null, inStock: false }))}
								>
									Clear filters
								</Button>
							{:else}
								<Button variant="secondary" href="/shop">Shop all products</Button>
							{/if}
						{/snippet}
					</EmptyState>
				{/if}
			{:catch error}
				<Alert tone="danger" title="Couldn’t load products">
					{errorMessage(error)}
					{#snippet actions()}<Button size="sm" variant="secondary" onclick={() => invalidateAll()}>Try again</Button>{/snippet}
				</Alert>
			{/await}
		</section>
	</div>
</div>

<Drawer bind:open={filtersOpen} side="left" title="Filters">
	<FilterPanel {filters} categories={data.categories} onchange={update} />
	{#snippet footer()}
		<Button full size="lg" onclick={() => (filtersOpen = false)}>
			{#await data.products}Show products{:then result}Show {result.totalElements} products{:catch}Close{/await}
		</Button>
	{/snippet}
</Drawer>

<style>
	.head {
		margin-top: var(--space-6);
	}
	.description {
		max-width: 40rem;
	}
	.layout {
		display: grid;
		gap: var(--space-8);
	}
	.sidebar {
		display: none;
	}
	.toolbar {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-3);
		margin-bottom: var(--space-6);
		padding-bottom: var(--space-4);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.count {
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.tools {
		display: flex;
		gap: var(--space-2);
	}
	.pages {
		display: flex;
		justify-content: center;
		margin-top: var(--space-12);
	}
	@media (min-width: 900px) {
		.layout {
			grid-template-columns: 15rem minmax(0, 1fr);
			gap: var(--space-12);
		}
		.sidebar {
			display: block;
		}
		.filters-button {
			display: none;
		}
	}
</style>
