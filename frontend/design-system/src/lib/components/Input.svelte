<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { HTMLInputAttributes } from 'svelte/elements';
	import { getFieldContext } from './field-context';

	type Props = Omit<HTMLInputAttributes, 'size' | 'value'> & {
		value?: string | number | null;
		size?: 'sm' | 'md' | 'lg';
		invalid?: boolean;
		/** Content before the text, such as a search icon or a currency sign. */
		leading?: Snippet;
		trailing?: Snippet;
		ref?: HTMLInputElement;
	};

	let {
		value = $bindable(),
		ref = $bindable(),
		size = 'md',
		invalid,
		leading,
		trailing,
		class: className,
		id,
		...rest
	}: Props = $props();

	const field = getFieldContext();
	const isInvalid = $derived(invalid ?? field?.invalid ?? false);
</script>

<div
	class={['k-control', className]}
	data-size={size}
	data-invalid={isInvalid || undefined}
	data-disabled={rest.disabled || undefined}
>
	{#if leading}<span class="k-adornment">{@render leading()}</span>{/if}
	<input
		bind:this={ref}
		bind:value
		{...rest}
		id={id ?? field?.id}
		required={rest.required ?? field?.required}
		aria-invalid={isInvalid || undefined}
		aria-describedby={rest['aria-describedby'] ?? field?.describedBy}
	/>
	{#if trailing}<span class="k-adornment">{@render trailing()}</span>{/if}
</div>
