<script module lang="ts">
	export type SelectOption = { value: string; label: string; disabled?: boolean };
</script>

<script lang="ts">
	import type { HTMLSelectAttributes } from 'svelte/elements';
	import ChevronDown from '@lucide/svelte/icons/chevron-down';
	import { getFieldContext } from './field-context';

	type Props = Omit<HTMLSelectAttributes, 'size' | 'value'> & {
		options: SelectOption[];
		value?: string | null;
		/** An empty first option, shown while nothing is chosen. */
		placeholder?: string;
		size?: 'sm' | 'md' | 'lg';
		invalid?: boolean;
	};

	let {
		options,
		value = $bindable(),
		placeholder,
		size = 'md',
		invalid,
		class: className,
		id,
		...rest
	}: Props = $props();

	const field = getFieldContext();
	const isInvalid = $derived(invalid ?? field?.invalid ?? false);
</script>

<div
	class={['k-control', 'select', className]}
	data-size={size}
	data-invalid={isInvalid || undefined}
	data-disabled={rest.disabled || undefined}
>
	<select
		bind:value
		{...rest}
		id={id ?? field?.id}
		required={rest.required ?? field?.required}
		aria-invalid={isInvalid || undefined}
		aria-describedby={rest['aria-describedby'] ?? field?.describedBy}
	>
		{#if placeholder !== undefined}
			<option value="" disabled={rest.required ?? field?.required}>{placeholder}</option>
		{/if}
		{#each options as option (option.value)}
			<option value={option.value} disabled={option.disabled}>{option.label}</option>
		{/each}
	</select>
	<span class="chevron" aria-hidden="true"><ChevronDown size={16} /></span>
</div>

<style>
	.select {
		position: relative;
		padding: 0;
	}
	select {
		flex: 1;
		min-width: 0;
		align-self: stretch;
		appearance: none;
		padding-block: 0;
		padding-inline: var(--space-3) var(--space-8);
		border: 0;
		background: transparent;
		outline: none;
		box-shadow: none;
		font-size: inherit;
		color: inherit;
		cursor: pointer;
	}
	.select[data-size='sm'] select {
		padding-inline: var(--space-2) var(--space-6);
	}
	.select[data-size='sm'] .chevron {
		right: var(--space-1-5);
	}
	.chevron {
		position: absolute;
		right: var(--space-2-5);
		top: 50%;
		translate: 0 -50%;
		display: flex;
		color: var(--color-text-muted);
		pointer-events: none;
	}
</style>
