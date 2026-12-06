<script lang="ts">
	import ArrowRight from '@lucide/svelte/icons/arrow-right';
	import { Alert, Button, ProductImage } from '@shop/ui';
	import ProductGrid from '#lib/components/ProductGrid.svelte';
	import { errorMessage } from '#lib/api.ts';

	let { data } = $props();
</script>

<svelte:head>
	<title>Kestrel · Well-made everyday goods</title>
</svelte:head>

<section class="hero">
	<div class="k-container hero-inner">
		<div class="copy">
			<p class="eyebrow">New this season</p>
			<h1 class="k-display title">Made slowly, used every day.</h1>
			<p class="lede">Well-made things for the home, the commute and the trail, chosen to be used daily and kept for years.</p>
			<div class="cta">
				<Button size="lg" href="/shop">Shop new arrivals <ArrowRight size={18} aria-hidden="true" /></Button>
				<Button size="lg" variant="secondary" href="#categories">Browse categories</Button>
			</div>
		</div>
		<div class="art" aria-hidden="true">
			{#await data.arrivals then products}
				{#each products.filter((p) => p.imageUrl).slice(0, 2) as product (product.id)}
					<ProductImage src={product.imageUrl} alt="" loading="eager" />
				{/each}
			{/await}
		</div>
	</div>
</section>

{#if data.categories.length}
	<section id="categories" class="k-container section" aria-labelledby="categories-title">
		<div class="section-head">
			<h2 id="categories-title" class="k-display section-title">Shop by category</h2>
		</div>
		<ul role="list" class="categories">
			{#each data.categories as category (category.id)}
				<li>
					<a href="/shop/{category.slug}" class="category">
						{#if category.imageUrl}
							<ProductImage src={category.imageUrl} alt="" ratio="1" />
						{:else}
							<!-- No image yet: the category's own names make the tile. -->
							<span class="tile" aria-hidden="true">
								<span class="k-display tile-name">{category.name}</span>
								<span class="tile-subs">{category.children.map((c) => c.name).join(' · ')}</span>
							</span>
						{/if}
						<span class="category-name">{category.name}</span>
						<span class="category-count">{category.productCount} {category.productCount === 1 ? 'product' : 'products'}</span>
					</a>
				</li>
			{/each}
		</ul>
	</section>
{/if}

<section class="k-container section" aria-labelledby="arrivals-title">
	<div class="section-head">
		<h2 id="arrivals-title" class="k-display section-title">New arrivals</h2>
		<a href="/shop" class="view-all">View all <ArrowRight size={16} aria-hidden="true" /></a>
	</div>
	{#await data.arrivals}
		<ProductGrid skeleton={4} />
	{:then products}
		<ProductGrid {products} />
	{:catch error}
		<Alert tone="danger" title="Couldn't load new arrivals">{errorMessage(error)}</Alert>
	{/await}
</section>

<style>
	.hero {
		background: var(--color-surface-muted);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.hero-inner {
		display: grid;
		gap: var(--space-10);
		padding-block: var(--space-12);
	}
	.copy {
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		gap: var(--space-5);
		max-width: 34rem;
	}
	.eyebrow {
		font-size: var(--text-xs);
		font-weight: var(--weight-semibold);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-accent-text);
	}
	.title {
		font-size: clamp(var(--text-4xl), 7vw, var(--text-6xl));
		line-height: 1;
	}
	.lede {
		font-size: var(--text-lg);
		color: var(--color-text-muted);
	}
	.cta {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-3);
		margin-top: var(--space-2);
	}
	.art {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		align-items: start;
		gap: var(--space-4);
	}
	.art > :global(:nth-child(2)) {
		margin-top: var(--space-12);
	}

	.section {
		margin-top: var(--space-16);
	}
	.section-head {
		display: flex;
		align-items: baseline;
		justify-content: space-between;
		gap: var(--space-4);
		margin-bottom: var(--space-6);
	}
	.section-title {
		font-size: var(--text-3xl);
	}
	.view-all {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		text-decoration: none;
		border-radius: var(--radius-xs);
	}
	.view-all:hover {
		text-decoration: underline;
	}

	.categories {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-4);
	}
	.category {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		text-decoration: none;
		border-radius: var(--radius-lg);
	}
	.tile {
		display: flex;
		flex-direction: column;
		justify-content: flex-end;
		gap: var(--space-2);
		aspect-ratio: 1;
		padding: var(--space-5);
		border-radius: var(--radius-lg);
		background: var(--color-surface-sunken);
		transition: background-color var(--duration-fast) var(--ease-out);
	}
	.category:hover .tile {
		background: var(--color-border-subtle);
	}
	.tile-name {
		font-size: var(--text-3xl);
		line-height: 1;
	}
	.tile-subs {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.category:hover .category-name {
		text-decoration: underline;
	}
	.category-name {
		font-weight: var(--weight-semibold);
	}
	.category-count {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}

	@media (min-width: 900px) {
		.hero-inner {
			grid-template-columns: 1fr 1fr;
			align-items: center;
			padding-block: var(--space-20);
		}
		.section {
			margin-top: var(--space-20);
		}
		.categories {
			grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
			gap: var(--space-6);
		}
	}
</style>
