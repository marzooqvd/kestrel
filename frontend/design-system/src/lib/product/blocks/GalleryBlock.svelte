<script lang="ts">
	import ChevronLeft from '@lucide/svelte/icons/chevron-left';
	import ChevronRight from '@lucide/svelte/icons/chevron-right';
	import ProductImage from '../ProductImage.svelte';
	import type { BlockComponentProps } from '../types';

	let { props, ctx }: BlockComponentProps<'gallery'> = $props();

	const images = $derived(
		ctx.product.images.length ? ctx.product.images : ctx.product.imageUrl ? [ctx.product.imageUrl] : []
	);
	let index = $state(0);
	const current = $derived(Math.min(index, Math.max(images.length - 1, 0)));
	const step = (delta: number) => (index = (current + delta + images.length) % images.length);
</script>

{#if props.style === 'grid' && images.length > 1}
	<div class="grid">
		{#each images as src, i (src + i)}
			<ProductImage
				{src}
				alt="{ctx.product.name}, image {i + 1} of {images.length}"
				ratio="4 / 5"
				loading={i < 2 ? 'eager' : 'lazy'}
			/>
		{/each}
	</div>
{:else}
	<div class="carousel" role="region" aria-roledescription="carousel" aria-label="{ctx.product.name} images">
		<div class="stage">
			<ProductImage
				src={images[current]}
				alt={images.length > 1
					? `${ctx.product.name}, image ${current + 1} of ${images.length}`
					: ctx.product.name}
				ratio="4 / 5"
				loading="eager"
			/>
			{#if images.length > 1}
				<button type="button" class="arrow prev" aria-label="Previous image" onclick={() => step(-1)}>
					<ChevronLeft size={18} aria-hidden="true" />
				</button>
				<button type="button" class="arrow next" aria-label="Next image" onclick={() => step(1)}>
					<ChevronRight size={18} aria-hidden="true" />
				</button>
				<span class="counter" aria-hidden="true">{current + 1} / {images.length}</span>
			{/if}
		</div>
		{#if images.length > 1}
			<div class="thumbs">
				{#each images as src, i (src + i)}
					<button
						type="button"
						class="thumb"
						aria-label="Show image {i + 1}"
						aria-current={i === current || undefined}
						onclick={() => (index = i)}
					>
						<img {src} alt="" loading="lazy" />
					</button>
				{/each}
			</div>
		{/if}
	</div>
{/if}

<style>
	.grid {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-3);
	}
	.carousel {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
	}
	.stage {
		position: relative;
	}
	.arrow {
		position: absolute;
		top: 50%;
		translate: 0 -50%;
		display: grid;
		place-items: center;
		width: 2.5rem;
		height: 2.5rem;
		border-radius: var(--radius-full);
		background: var(--color-surface-glass);
		backdrop-filter: blur(8px);
		color: var(--color-text);
		box-shadow: var(--shadow-md);
		opacity: 0;
		transition:
			opacity var(--duration-base) var(--ease-out),
			background-color var(--duration-fast);
	}
	.stage:hover .arrow,
	.arrow:focus-visible {
		opacity: 1;
	}
	.arrow:hover {
		background: var(--color-surface);
	}
	.prev {
		left: var(--space-3);
	}
	.next {
		right: var(--space-3);
	}
	.counter {
		position: absolute;
		right: var(--space-3);
		bottom: var(--space-3);
		padding: var(--space-0-5) var(--space-2);
		border-radius: var(--radius-full);
		background: var(--color-scrim);
		color: var(--color-text-inverse);
		font-size: var(--text-2xs);
		font-weight: var(--weight-medium);
		font-variant-numeric: tabular-nums;
		letter-spacing: 0.04em;
	}
	@media (hover: none) {
		.arrow {
			opacity: 1;
		}
	}
	.thumbs {
		display: flex;
		gap: var(--space-2);
		overflow-x: auto;
		scrollbar-width: none;
		/* Room for the selected outline, which overflow would clip. */
		padding: 4px;
		margin: -4px;
	}
	.thumb {
		flex: none;
		width: 4.25rem;
		aspect-ratio: 4 / 5;
		overflow: hidden;
		border-radius: var(--radius-md);
		background: var(--color-surface-sunken);
		opacity: 0.6;
		outline: 1.5px solid transparent;
		outline-offset: 2px;
		transition:
			opacity var(--duration-fast),
			outline-color var(--duration-fast);
	}
	.thumb:hover {
		opacity: 1;
	}
	.thumb[aria-current='true'] {
		opacity: 1;
		outline-color: var(--color-text);
	}
	.thumb img {
		width: 100%;
		height: 100%;
		object-fit: cover;
	}
</style>
