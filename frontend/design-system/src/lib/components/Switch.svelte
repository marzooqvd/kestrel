<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { HTMLInputAttributes } from 'svelte/elements';

	type Props = Omit<HTMLInputAttributes, 'type' | 'checked' | 'role'> & {
		checked?: boolean;
		children?: Snippet;
	};

	let { checked = $bindable(false), children, class: className, ...rest }: Props = $props();
</script>

<label class={['switch', { disabled: rest.disabled }, className]}>
	<input type="checkbox" role="switch" bind:checked {...rest} />
	<span class="track" aria-hidden="true"><span class="thumb"></span></span>
	{#if children}<span class="label">{@render children()}</span>{/if}
</label>

<style>
	.switch {
		position: relative;
		display: inline-flex;
		align-items: center;
		gap: var(--space-2-5);
		cursor: pointer;
		font-size: var(--text-sm);
	}
	.disabled {
		cursor: not-allowed;
		color: var(--color-text-disabled);
	}
	input {
		position: absolute;
		inset: 0;
		width: 100%;
		height: 100%;
		margin: 0;
		opacity: 0;
		cursor: inherit;
	}
	.track {
		flex: none;
		display: inline-flex;
		align-items: center;
		width: 2.25rem;
		height: 1.25rem;
		padding: 2px;
		border-radius: var(--radius-full);
		background: var(--color-border-strong);
		transition: background-color var(--duration-base) var(--ease-out);
	}
	.thumb {
		width: 1rem;
		height: 1rem;
		border-radius: var(--radius-full);
		background: var(--color-surface);
		box-shadow: var(--shadow-sm);
		transition: transform var(--duration-base) var(--ease-spring);
	}
	.switch:hover input:not(:disabled) + .track {
		background: var(--color-border-hover);
	}
	input:checked + .track,
	.switch:hover input:checked:not(:disabled) + .track {
		background: var(--color-accent);
	}
	input:checked + .track .thumb {
		transform: translateX(1rem);
	}
	input:disabled + .track {
		opacity: 0.5;
	}
	input:focus-visible + .track {
		box-shadow: var(--focus-ring);
	}
</style>
