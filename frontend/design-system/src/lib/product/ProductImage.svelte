<script lang="ts">
	import ImageIcon from '@lucide/svelte/icons/image';

	type Props = {
		src: string | null | undefined;
		alt: string;
		/** CSS aspect ratio of the frame. */
		ratio?: string;
		loading?: 'lazy' | 'eager';
		class?: string;
	};

	let { src, alt, ratio = '4 / 5', loading = 'lazy', class: className }: Props = $props();
</script>

<div class={['frame', className]} style:aspect-ratio={ratio}>
	{#if src}
		<img {src} {alt} {loading} decoding="async" />
	{:else}
		<span class="placeholder" role="img" aria-label="{alt} (no image)">
			<ImageIcon size={28} strokeWidth={1.5} aria-hidden="true" />
		</span>
	{/if}
</div>

<style>
	.frame {
		position: relative;
		overflow: hidden;
		border-radius: var(--radius-lg);
		background: var(--color-surface-sunken);
	}
	img {
		width: 100%;
		height: 100%;
		object-fit: cover;
		transition: transform var(--duration-slow) var(--ease-out);
	}
	.placeholder {
		position: absolute;
		inset: 0;
		display: grid;
		place-items: center;
		color: var(--color-text-disabled);
	}
</style>
