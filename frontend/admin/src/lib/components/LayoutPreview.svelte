<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { Layout, ProductDetail, ProductSummary } from '@shop/api';
	import { EmptyState, ProductLayout } from '@shop/ui';
	import Monitor from '@lucide/svelte/icons/monitor';
	import PackageOpen from '@lucide/svelte/icons/package-open';
	import Smartphone from '@lucide/svelte/icons/smartphone';

	type Props = {
		layout: Layout;
		product: ProductDetail | null;
		related: ProductSummary[];
		/** The block outlined in the preview. */
		selectedId?: string | null;
		/** Called with the block a person clicked in the preview. */
		onselect?: (id: string) => void;
		/** Extra controls in the preview header, such as a product picker. */
		tools?: Snippet;
	};
	let { layout, product, related, selectedId = null, onselect, tools }: Props = $props();

	// The preview renders at the storefront's width and is scaled down to fit, so it matches the real page.
	const widths = { desktop: 1200, mobile: 390 } as const;
	let device = $state<keyof typeof widths>('desktop');
	let frameWidth = $state(800);
	let frame = $state<HTMLDivElement>();
	const scale = $derived(Math.min(1, (frameWidth - 32) / widths[device]));
	const preview = $derived(product && { ...product, layout });

	// The page itself is inert (no focus, no add-to-cart), so a click is matched to a block by position.
	function pick(event: MouseEvent) {
		for (const el of frame?.querySelectorAll<HTMLElement>('[data-block-id]') ?? []) {
			const r = el.getBoundingClientRect();
			if (event.clientX >= r.left && event.clientX <= r.right && event.clientY >= r.top && event.clientY <= r.bottom) {
				onselect?.(el.dataset.blockId!);
				return;
			}
		}
	}

	$effect(() => {
		void JSON.stringify(layout);
		void device;
		if (!frame) return;
		for (const el of frame.querySelectorAll<HTMLElement>('[data-block-id]')) {
			const selected = el.dataset.blockId === selectedId;
			el.toggleAttribute('data-selected', selected);
			if (selected) reveal(frame, el);
		}
	});

	/** Scrolls the frame, and only the frame, so a selected block below the fold comes into view. */
	function reveal(container: HTMLElement, el: HTMLElement) {
		const box = container.getBoundingClientRect();
		const r = el.getBoundingClientRect();
		if (r.top < box.top || r.bottom > box.bottom) container.scrollBy({ top: r.top - box.top - 24, behavior: 'smooth' });
	}
</script>

<section class="preview" aria-label="Live preview">
	<header class="bar">
		<span class="title">Preview</span>
		{@render tools?.()}
		<div class="devices" role="group" aria-label="Preview width">
			<button type="button" aria-pressed={device === 'desktop'} onclick={() => (device = 'desktop')}>
				<Monitor size={15} aria-hidden="true" /><span>Desktop</span>
			</button>
			<button type="button" aria-pressed={device === 'mobile'} onclick={() => (device = 'mobile')}>
				<Smartphone size={15} aria-hidden="true" /><span>Mobile</span>
			</button>
		</div>
	</header>
	<div class="frame" bind:this={frame} bind:clientWidth={frameWidth} role="presentation" onclick={pick}>
		{#if preview}
			<div class="page" style:width="{widths[device]}px" style:zoom={scale} inert>
				<ProductLayout
					product={preview}
					{related}
					inWishlist={false}
					onAddToCart={() => {}}
					onToggleWishlist={() => {}}
					productHref={() => '#'}
				/>
			</div>
		{:else}
			<EmptyState icon={PackageOpen} title="Nothing to preview yet" description="Create a product to see the layout with real content." />
		{/if}
	</div>
</section>

<style>
	.preview {
		display: flex;
		flex-direction: column;
		min-width: 0;
		overflow: hidden;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		background: var(--color-surface-sunken);
	}
	.bar {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-2-5) var(--space-3) var(--space-2-5) var(--space-4);
		border-bottom: 1px solid var(--color-border);
		background: var(--color-surface);
	}
	.title {
		margin-right: auto;
		font-size: var(--text-sm);
		font-weight: var(--weight-semibold);
	}
	.devices {
		display: inline-flex;
		padding: var(--space-0-5);
		border-radius: var(--radius-md);
		background: var(--color-surface-sunken);
	}
	.devices button {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1-5);
		height: 1.75rem;
		padding: 0 var(--space-2-5);
		border-radius: var(--radius-sm);
		color: var(--color-text-muted);
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
	}
	.devices button[aria-pressed='true'] {
		background: var(--color-surface);
		box-shadow: var(--shadow-xs);
		color: var(--color-text);
	}
	.frame {
		flex: 1;
		padding: var(--space-4);
		overflow: auto;
		cursor: pointer;
	}
	.page {
		margin-inline: auto;
		padding: 48px 40px 64px;
		border-radius: 12px;
		background: var(--color-bg);
		box-shadow: var(--shadow-md);
	}
	.page :global([data-block-id]) {
		border-radius: 10px;
		outline: 2px solid transparent;
		outline-offset: 10px;
		transition: outline-color var(--duration-fast) var(--ease-out);
	}
	.page :global([data-selected]) {
		outline-color: var(--color-accent);
	}
</style>
