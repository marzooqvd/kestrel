<script lang="ts">
	import '@shop/ui/styles.css';
	import '../app.css';
	import { Toaster } from '@shop/ui';
	import { afterNavigate } from '$app/navigation';
	import { navigating } from '$app/state';
	import CartDrawer from '#lib/components/CartDrawer.svelte';
	import SiteFooter from '#lib/components/SiteFooter.svelte';
	import SiteHeader from '#lib/components/SiteHeader.svelte';
	import { ui } from '#lib/state.svelte.ts';

	let { data, children } = $props();

	afterNavigate(() => (ui.cartOpen = false));
</script>

<svelte:head>
	<title>Kestrel</title>
</svelte:head>

<a class="skip-link" href="#main">Skip to content</a>
{#if navigating.to}<div class="progress" aria-hidden="true"></div>{/if}

<SiteHeader categories={data.categories} />
<main id="main" tabindex="-1">
	{@render children()}
</main>
<SiteFooter categories={data.categories} />

<CartDrawer />
<Toaster />
