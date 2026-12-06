<script lang="ts">
	import type { Snippet } from 'svelte';
	import CircleAlert from '@lucide/svelte/icons/circle-alert';
	import { setFieldContext } from './field-context';

	type Props = {
		label: string;
		hint?: string;
		/** Replaces the hint, marks the control invalid and is announced with it. */
		error?: string | null;
		required?: boolean;
		/** Visually hides the label but keeps it for screen readers. */
		hideLabel?: boolean;
		id?: string;
		class?: string;
		children: Snippet;
	};

	const uid = $props.id();
	let {
		label,
		hint,
		error,
		required = false,
		hideLabel = false,
		id = `field-${uid}`,
		class: className,
		children
	}: Props = $props();

	const messageId = $derived(error ? `${id}-error` : hint ? `${id}-hint` : undefined);

	setFieldContext({
		get id() {
			return id;
		},
		get describedBy() {
			return messageId;
		},
		get invalid() {
			return !!error;
		},
		get required() {
			return required;
		}
	});
</script>

<div class={['field', className]}>
	<label for={id} class={['label', { 'k-sr-only': hideLabel }]}>
		{label}
		{#if required}<span class="required" aria-hidden="true">*</span>{/if}
	</label>
	{@render children()}
	{#if error}
		<p id={messageId} class="message error">
			<CircleAlert size={14} aria-hidden="true" />
			<span>{error}</span>
		</p>
	{:else if hint}
		<p id={messageId} class="message">{hint}</p>
	{/if}
</div>

<style>
	.field {
		display: flex;
		flex-direction: column;
		gap: var(--space-1-5);
		min-width: 0;
	}
	.label {
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		color: var(--color-text);
		line-height: var(--leading-snug);
	}
	.required {
		color: var(--color-accent);
		margin-left: var(--space-0-5);
	}
	.message {
		display: flex;
		align-items: flex-start;
		gap: var(--space-1-5);
		font-size: var(--text-xs);
		color: var(--color-text-muted);
		line-height: var(--leading-snug);
	}
	.message :global(svg) {
		flex: none;
		margin-top: 1px;
	}
	.error {
		color: var(--color-danger-text);
	}
</style>
