<script lang="ts">
	let {
		size = 16,
		label = 'Loading',
		class: className
	}: { size?: number; label?: string; class?: string } = $props();
</script>

<span class={['spinner', className]} role="status" style:--size="{size}px">
	<svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
		<circle cx="12" cy="12" r="9.5" stroke="currentColor" stroke-opacity="0.2" stroke-width="3" />
		<path d="M21.5 12A9.5 9.5 0 0 0 12 2.5" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
	</svg>
	<span class="k-sr-only">{label}</span>
</span>

<style>
	.spinner {
		display: inline-flex;
		width: var(--size);
		height: var(--size);
		flex: none;
	}
	svg {
		width: 100%;
		height: 100%;
		animation: spin 0.7s linear infinite;
	}
	@keyframes spin {
		to {
			transform: rotate(360deg);
		}
	}
</style>
