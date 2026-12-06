<script lang="ts">
	import type { Snippet } from 'svelte';
	import X from '@lucide/svelte/icons/x';
	import type { Tone } from '../types';
	import { toneIcons } from './tone-icons';

	type Props = {
		tone?: Tone;
		title?: string;
		/** Shows a close button that calls this. */
		onclose?: () => void;
		/** Buttons or links under the message. */
		actions?: Snippet;
		class?: string;
		children?: Snippet;
	};

	let { tone = 'info', title, onclose, actions, class: className, children }: Props = $props();
	const Icon = $derived(toneIcons[tone]);
</script>

<div class={['alert', `k-tone-${tone}`, className]} role={tone === 'danger' ? 'alert' : 'status'}>
	<span class="icon"><Icon size={18} aria-hidden="true" /></span>
	<div class="content">
		{#if title}<p class="title">{title}</p>{/if}
		{#if children}<div class="message">{@render children()}</div>{/if}
		{#if actions}<div class="actions">{@render actions()}</div>{/if}
	</div>
	{#if onclose}
		<button type="button" class="close" aria-label="Dismiss" onclick={onclose}>
			<X size={16} aria-hidden="true" />
		</button>
	{/if}
</div>

<style>
	.alert {
		display: flex;
		align-items: flex-start;
		gap: var(--space-3);
		padding: var(--space-3) var(--space-4);
		border: 1px solid var(--tone-border);
		border-radius: var(--radius-lg);
		background: var(--tone-subtle);
		color: var(--tone-text);
		font-size: var(--text-sm);
		line-height: var(--leading-normal);
	}
	.icon {
		display: flex;
		flex: none;
		margin-top: 1px;
		color: var(--tone-solid);
	}
	.content {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		gap: var(--space-0-5);
	}
	.title {
		font-weight: var(--weight-semibold);
	}
	.title + .message {
		opacity: 0.92;
	}
	.actions {
		display: flex;
		gap: var(--space-2);
		margin-top: var(--space-2);
	}
	.close {
		display: flex;
		flex: none;
		padding: var(--space-1);
		margin: calc(var(--space-1) * -1) calc(var(--space-1) * -1) 0 0;
		border-radius: var(--radius-sm);
		color: inherit;
		opacity: 0.7;
		transition: opacity var(--duration-fast);
	}
	.close:hover {
		opacity: 1;
		background: var(--color-fill-hover);
	}
</style>
