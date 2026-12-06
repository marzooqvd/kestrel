<script lang="ts">
	let { collapsed = false }: { collapsed?: boolean } = $props();
</script>

<span class="brand">
	<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
		<path d="M2 14 L12 5 L22 14 L16 12 L12 19 L8 12 Z" fill="currentColor" />
	</svg>
	{#if collapsed}
		<span class="k-sr-only">Kestrel Admin</span>
	{:else}
		<span class="k-display name">Kestrel</span>
		<span class="tag">Admin</span>
	{/if}
</span>

<style>
	.brand {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		color: var(--color-text);
	}
	svg {
		flex: none;
		color: var(--color-accent);
	}
	.name {
		font-size: var(--text-xl);
		line-height: 1;
	}
	.tag {
		padding: 0.125rem var(--space-1-5);
		border-radius: var(--radius-xs);
		background: var(--color-surface-sunken);
		color: var(--color-text-muted);
		font-size: var(--text-2xs);
		font-weight: var(--weight-semibold);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
	}
</style>
