<script lang="ts">
	import { Breadcrumbs, ProductLayout } from '@shop/ui';
	import { page } from '$app/state';
	import { addToCart, toggleWishlist, wishlist } from '#lib/state.svelte.ts';

	let { data } = $props();

	const product = $derived(data.product);
	const crumbs = $derived([
		{ label: 'Home', href: '/' },
		{ label: product.category.name, href: `/shop/${product.category.slug}` },
		...(product.subcategory
			? [{ label: product.subcategory.name, href: `/shop/${product.category.slug}/${product.subcategory.slug}` }]
			: []),
		{ label: product.name }
	]);
</script>

<svelte:head>
	<title>{product.name} · Kestrel</title>
	<meta name="description" content={product.description.slice(0, 160)} />
</svelte:head>

<div class="k-container page product-page">
	<Breadcrumbs items={crumbs} class="crumbs" />
	<!-- The admin-configured layout decides which blocks render and where. -->
	<ProductLayout
		{product}
		related={data.related}
		inWishlist={wishlist.ids.has(product.id)}
		onAddToCart={(quantity) => addToCart(product, quantity)}
		onToggleWishlist={() => toggleWishlist(product, page.url.pathname)}
	/>
</div>

<style>
	.product-page {
		/* Clears the sticky site header (two rows on desktop). */
		--product-sticky-top: 8.5rem;
	}
	.product-page :global(.crumbs) {
		margin-bottom: var(--space-8);
	}
</style>
