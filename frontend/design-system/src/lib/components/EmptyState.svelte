<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { IconComponent } from '../types';

	type Props = {
		title: string;
		description?: string;
		icon?: IconComponent;
		actions?: Snippet;
		class?: string;
	};

	let { title, description, icon: Icon, actions, class: className }: Props = $props();
</script>

<div class={['empty', className]}>
	{#if Icon}
		<span class="icon"><Icon size={22} aria-hidden="true" /></span>
	{/if}
	<h3 class="title">{title}</h3>
	{#if description}<p class="description">{description}</p>{/if}
	{#if actions}<div class="actions">{@render actions()}</div>{/if}
</div>

<style>
	.empty {
		display: flex;
		flex-direction: column;
		align-items: center;
		text-align: center;
		padding: var(--space-12) var(--space-6);
	}
	.icon {
		display: grid;
		place-items: center;
		width: 3rem;
		height: 3rem;
		margin-bottom: var(--space-4);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		border: 1px solid var(--color-border);
		box-shadow: var(--shadow-sm);
		color: var(--color-text-muted);
	}
	.title {
		font-size: var(--text-md);
		font-weight: var(--weight-semibold);
	}
	.description {
		max-width: 22rem;
		margin-top: var(--space-1-5);
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.actions {
		display: flex;
		gap: var(--space-2);
		margin-top: var(--space-5);
	}
</style>
