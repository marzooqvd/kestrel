<script lang="ts">
	import type { BlockComponentProps } from '../types';
	import { toneIcons } from '../../components/tone-icons';

	let { props }: BlockComponentProps<'banner'> = $props();
	const Icon = $derived(toneIcons[props.tone]);
</script>

<div class={['banner', `k-tone-${props.tone}`]}>
	<Icon size={18} aria-hidden="true" />
	<p>{props.text}</p>
</div>

<style>
	.banner {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: var(--space-3);
		padding: var(--space-4) var(--space-6);
		border: 1px solid var(--tone-border);
		border-radius: var(--radius-lg);
		background: var(--tone-subtle);
		color: var(--tone-text);
		font-weight: var(--weight-medium);
		text-align: center;
	}
	.banner :global(svg) {
		flex: none;
		color: var(--tone-solid);
	}
	/* The accent banner is the one loud surface in the system: solid rust. */
	.k-tone-accent {
		border-color: transparent;
		background: var(--color-accent);
		color: var(--color-accent-fg);
	}
	.k-tone-accent :global(svg) {
		color: currentColor;
	}
</style>
