<script lang="ts">
	type Props = {
		width?: string;
		height?: string;
		/** Any radius token name, such as 'md' or 'full'. */
		radius?: 'xs' | 'sm' | 'md' | 'lg' | 'xl' | 'full';
		class?: string;
	};

	let { width = '100%', height = '1rem', radius = 'md', class: className }: Props = $props();
</script>

<span
	class={['skeleton', className]}
	style:width
	style:height
	style:border-radius="var(--radius-{radius})"
	aria-hidden="true"
></span>

<style>
	.skeleton {
		display: block;
		background: linear-gradient(
				90deg,
				transparent 0%,
				rgb(255 255 255 / 0.55) 50%,
				transparent 100%
			)
			0 0 / 200% 100% no-repeat,
			var(--color-surface-sunken);
		animation: shimmer 1.4s var(--ease-in-out) infinite;
	}
	@keyframes shimmer {
		from {
			background-position: 150% 0, 0 0;
		}
		to {
			background-position: -50% 0, 0 0;
		}
	}
	@media (prefers-reduced-motion: reduce) {
		.skeleton {
			animation: none;
		}
	}
</style>
