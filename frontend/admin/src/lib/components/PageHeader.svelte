<script lang="ts">
	import type { Snippet } from 'svelte';
	import ArrowLeft from '@lucide/svelte/icons/arrow-left';

	type Props = {
		title: string;
		description?: string;
		/** A link back to the parent list, shown above the title. */
		back?: { href: string; label: string };
		/** Badges or other status next to the title. */
		meta?: Snippet;
		actions?: Snippet;
	};

	let { title, description, back, meta, actions }: Props = $props();
</script>

<svelte:head><title>{title} · Kestrel Admin</title></svelte:head>

<header class="page-header">
	{#if back}
		<a class="back" href={back.href}><ArrowLeft size={15} aria-hidden="true" />{back.label}</a>
	{/if}
	<div class="row">
		<div class="heading">
			<div class="title-row">
				<h1>{title}</h1>
				{@render meta?.()}
			</div>
			{#if description}<p class="description">{description}</p>{/if}
		</div>
		{#if actions}<div class="actions">{@render actions()}</div>{/if}
	</div>
</header>

<style>
	.page-header {
		display: grid;
		gap: var(--space-2);
		margin-bottom: var(--space-6);
	}
	.back {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1-5);
		justify-self: start;
		border-radius: var(--radius-xs);
		color: var(--color-text-muted);
		font-size: var(--text-sm);
		text-decoration: none;
	}
	.back:hover {
		color: var(--color-text);
	}
	.row {
		display: flex;
		flex-wrap: wrap;
		align-items: flex-end;
		justify-content: space-between;
		gap: var(--space-4);
	}
	.heading {
		display: grid;
		gap: var(--space-1);
		min-width: 0;
	}
	.title-row {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-3);
	}
	h1 {
		font-size: var(--text-2xl);
		letter-spacing: var(--tracking-tight);
	}
	.description {
		color: var(--color-text-muted);
		font-size: var(--text-sm);
	}
	.actions {
		display: flex;
		flex-wrap: wrap;
		gap: var(--space-2);
	}
</style>
