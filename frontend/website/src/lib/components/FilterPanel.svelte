<script lang="ts">
	import Search from '@lucide/svelte/icons/search';
	import type { Category } from '@shop/api';
	import { Button, Checkbox, Field, Input } from '@shop/ui';
	import { filtersHref, hasNarrowing, withFilters, type CatalogFilters } from '#lib/filters.ts';

	type Props = {
		filters: CatalogFilters;
		categories: Category[];
		onchange: (patch: Partial<CatalogFilters>) => void;
	};

	let { filters, categories, onchange }: Props = $props();

	// Category links keep the other filters, so switching category doesn't drop a price range.
	const href = (category: string | null, subcategory: string | null = null) =>
		filtersHref(withFilters(filters, { category, subcategory }));
	const current = (category: string | null, subcategory: string | null = null) =>
		filters.category === category && filters.subcategory === subcategory ? 'page' : undefined;
	const clearHref = $derived(filtersHref(withFilters(filters, { q: '', minPrice: null, maxPrice: null, inStock: false })));

	function submitKeyword(event: SubmitEvent) {
		event.preventDefault();
		onchange({ q: String(new FormData(event.currentTarget as HTMLFormElement).get('q') ?? '').trim() });
	}

	function changePrice(event: Event) {
		event.preventDefault();
		const data = new FormData(event.currentTarget as HTMLFormElement);
		const read = (key: string) => {
			const text = String(data.get(key) ?? '').trim();
			const n = Number(text);
			return text && Number.isFinite(n) && n >= 0 ? n : null;
		};
		let [minPrice, maxPrice] = [read('min'), read('max')];
		if (minPrice !== null && maxPrice !== null && minPrice > maxPrice) [minPrice, maxPrice] = [maxPrice, minPrice];
		if (minPrice !== filters.minPrice || maxPrice !== filters.maxPrice) onchange({ minPrice, maxPrice });
	}
</script>

<div class="panel">
	<form role="search" onsubmit={submitKeyword}>
		<Field label="Keyword">
			<Input type="search" name="q" value={filters.q} placeholder="Search these products">
				{#snippet leading()}<Search size={16} aria-hidden="true" />{/snippet}
			</Input>
		</Field>
	</form>

	<section aria-labelledby="filter-category">
		<h2 id="filter-category" class="heading">Category</h2>
		<ul role="list" class="tree">
			<li><a href={href(null)} aria-current={current(null)}>All products</a></li>
			{#each categories as category (category.id)}
				<li>
					<a href={href(category.slug)} aria-current={current(category.slug)}>
						{category.name}<span class="count">{category.productCount}</span>
					</a>
					{#if category.children.length && filters.category === category.slug}
						<ul role="list" class="tree sub">
							{#each category.children as sub (sub.id)}
								<li>
									<a href={href(category.slug, sub.slug)} aria-current={current(category.slug, sub.slug)}>
										{sub.name}<span class="count">{sub.productCount}</span>
									</a>
								</li>
							{/each}
						</ul>
					{/if}
				</li>
			{/each}
		</ul>
	</section>

	<section aria-labelledby="filter-price">
		<h2 id="filter-price" class="heading">Price</h2>
		<form class="price" onchange={changePrice} onsubmit={changePrice}>
			<Field label="Minimum price" hideLabel>
				<Input type="number" name="min" min="0" step="any" inputmode="decimal" placeholder="Min" value={filters.minPrice}>
					{#snippet leading()}${/snippet}
				</Input>
			</Field>
			<span class="dash" aria-hidden="true">to</span>
			<Field label="Maximum price" hideLabel>
				<Input type="number" name="max" min="0" step="any" inputmode="decimal" placeholder="Max" value={filters.maxPrice}>
					{#snippet leading()}${/snippet}
				</Input>
			</Field>
		</form>
	</section>

	<section aria-labelledby="filter-availability">
		<h2 id="filter-availability" class="heading">Availability</h2>
		<Checkbox checked={filters.inStock} onchange={(e) => onchange({ inStock: e.currentTarget.checked })}>
			In stock only
		</Checkbox>
	</section>

	{#if hasNarrowing(filters)}
		<Button variant="secondary" href={clearHref}>Clear filters</Button>
	{/if}
</div>

<style>
	.panel {
		display: flex;
		flex-direction: column;
		align-items: stretch;
		gap: var(--space-8);
	}
	.heading {
		margin-bottom: var(--space-3);
		font-size: var(--text-xs);
		font-weight: var(--weight-semibold);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-text-muted);
	}
	.tree {
		display: flex;
		flex-direction: column;
		gap: var(--space-0-5);
	}
	.tree a {
		display: flex;
		justify-content: space-between;
		gap: var(--space-2);
		padding: var(--space-1-5) var(--space-2);
		margin-inline: calc(-1 * var(--space-2));
		border-radius: var(--radius-sm);
		font-size: var(--text-sm);
		text-decoration: none;
	}
	.tree a:hover {
		background: var(--color-fill-hover);
	}
	.tree a[aria-current='page'] {
		background: var(--color-accent-subtle);
		color: var(--color-accent-text);
		font-weight: var(--weight-medium);
	}
	.sub {
		margin: var(--space-0-5) 0 var(--space-1) var(--space-3);
		padding-left: var(--space-2);
		border-left: 1px solid var(--color-border);
	}
	.count {
		color: var(--color-text-subtle);
		font-variant-numeric: tabular-nums;
	}
	.price {
		display: grid;
		grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
		align-items: center;
		gap: var(--space-2);
	}
	.dash {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
</style>
