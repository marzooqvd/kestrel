<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { HTMLInputAttributes } from 'svelte/elements';

	type Props = Omit<HTMLInputAttributes, 'type' | 'checked'> & {
		checked?: boolean;
		indeterminate?: boolean;
		/** Smaller second line under the label. */
		description?: string;
		children?: Snippet;
	};

	let {
		checked = $bindable(false),
		indeterminate = $bindable(false),
		description,
		children,
		class: className,
		...rest
	}: Props = $props();
</script>

<label class={['check', { disabled: rest.disabled }, className]}>
	<input type="checkbox" bind:checked bind:indeterminate {...rest} />
	{#if children || description}
		<span class="text">
			{#if children}<span class="label">{@render children()}</span>{/if}
			{#if description}<span class="description">{description}</span>{/if}
		</span>
	{/if}
</label>

<style>
	.check {
		display: inline-flex;
		align-items: flex-start;
		gap: var(--space-2-5);
		cursor: pointer;
		font-size: var(--text-sm);
		line-height: 1.25rem;
	}
	.disabled {
		cursor: not-allowed;
		color: var(--color-text-disabled);
	}
	input {
		appearance: none;
		flex: none;
		width: 1.125rem;
		height: 1.125rem;
		margin-top: 0.0625rem;
		border: 1px solid var(--color-border-hover);
		border-radius: var(--radius-xs);
		background: var(--color-surface) center / 100% no-repeat;
		box-shadow: var(--shadow-xs);
		cursor: inherit;
		transition:
			background-color var(--duration-fast) var(--ease-out),
			border-color var(--duration-fast) var(--ease-out);
	}
	input:hover:not(:disabled) {
		border-color: var(--color-text-muted);
	}
	input:checked,
	input:indeterminate {
		background-color: var(--color-accent);
		border-color: var(--color-accent);
	}
	input:checked {
		background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 18 18' fill='none' stroke='white' stroke-width='2.2' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='M4.5 9.5l3 3 6-7'/%3E%3C/svg%3E");
	}
	input:indeterminate {
		background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 18 18' fill='none' stroke='white' stroke-width='2.2' stroke-linecap='round'%3E%3Cpath d='M5 9h8'/%3E%3C/svg%3E");
	}
	input:disabled {
		background-color: var(--color-surface-sunken);
		border-color: var(--color-border);
		box-shadow: none;
	}
	input:focus-visible {
		box-shadow: var(--focus-ring);
	}
	.text {
		display: flex;
		flex-direction: column;
	}
	.label {
		color: inherit;
	}
	.description {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
		line-height: var(--leading-snug);
	}
</style>
