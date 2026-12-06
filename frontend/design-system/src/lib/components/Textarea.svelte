<script lang="ts">
	import type { HTMLTextareaAttributes } from 'svelte/elements';
	import { getFieldContext } from './field-context';

	type Props = Omit<HTMLTextareaAttributes, 'value'> & {
		value?: string | null;
		invalid?: boolean;
	};

	let { value = $bindable(), invalid, rows = 4, class: className, id, ...rest }: Props = $props();

	const field = getFieldContext();
	const isInvalid = $derived(invalid ?? field?.invalid ?? false);
</script>

<div
	class={['k-control', 'textarea', className]}
	data-invalid={isInvalid || undefined}
	data-disabled={rest.disabled || undefined}
>
	<textarea
		bind:value
		{rows}
		{...rest}
		id={id ?? field?.id}
		required={rest.required ?? field?.required}
		aria-invalid={isInvalid || undefined}
		aria-describedby={rest['aria-describedby'] ?? field?.describedBy}
	></textarea>
</div>

<style>
	.textarea {
		align-items: stretch;
		padding-block: var(--space-2);
	}
	textarea {
		resize: vertical;
		line-height: var(--leading-normal);
		min-height: 4.5em;
	}
</style>
