<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { Tone } from '../types';

	type Props = {
		tone?: Tone;
		/** A small status dot before the label. */
		dot?: boolean;
		size?: 'sm' | 'md';
		class?: string;
		children: Snippet;
	};

	let { tone = 'neutral', dot = false, size = 'md', class: className, children }: Props = $props();
</script>

<span class={['badge', `k-tone-${tone}`, size, className]}>
	{#if dot}<span class="dot" aria-hidden="true"></span>{/if}
	{@render children()}
</span>

<style>
	.badge {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1-5);
		height: 1.5rem;
		padding-inline: var(--space-2);
		border: 1px solid var(--tone-border);
		border-radius: var(--radius-full);
		background: var(--tone-subtle);
		color: var(--tone-text);
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		line-height: 1;
		white-space: nowrap;
		font-variant-numeric: tabular-nums;
	}
	.sm {
		height: 1.25rem;
		padding-inline: var(--space-1-5);
		font-size: var(--text-2xs);
	}
	.dot {
		width: 6px;
		height: 6px;
		border-radius: var(--radius-full);
		background: var(--tone-solid);
	}
</style>
