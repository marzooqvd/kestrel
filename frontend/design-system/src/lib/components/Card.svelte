<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { HTMLAttributes } from 'svelte/elements';

	type Props = HTMLAttributes<HTMLElement> & {
		title?: string;
		description?: string;
		/** Right side of the header, such as a button or a menu. */
		actions?: Snippet;
		footer?: Snippet;
		padding?: 'none' | 'sm' | 'md' | 'lg';
		/** Flat cards drop the shadow, for cards nested in other surfaces. */
		flat?: boolean;
		children?: Snippet;
	};

	let {
		title,
		description,
		actions,
		footer,
		padding = 'md',
		flat = false,
		children,
		class: className,
		...rest
	}: Props = $props();
</script>

<section {...rest} class={['card', `pad-${padding}`, { flat }, className]}>
	{#if title || actions}
		<header class="header">
			<div class="heading">
				{#if title}<h3 class="title">{title}</h3>{/if}
				{#if description}<p class="description">{description}</p>{/if}
			</div>
			{#if actions}<div class="actions">{@render actions()}</div>{/if}
		</header>
	{/if}
	{#if children}<div class="body">{@render children()}</div>{/if}
	{#if footer}<footer class="footer">{@render footer()}</footer>{/if}
</section>

<style>
	.card {
		--pad: var(--space-6);
		display: flex;
		flex-direction: column;
		min-width: 0;
		background: var(--color-surface);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		box-shadow: var(--shadow-sm);
	}
	.flat {
		box-shadow: none;
	}
	.pad-none {
		--pad: 0;
	}
	.pad-sm {
		--pad: var(--space-4);
	}
	.pad-lg {
		--pad: var(--space-8);
	}
	.header {
		display: flex;
		align-items: flex-start;
		justify-content: space-between;
		gap: var(--space-4);
		padding: var(--pad) var(--pad) 0;
	}
	.pad-none .header {
		padding: var(--space-5) var(--space-6) var(--space-4);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.heading {
		display: flex;
		flex-direction: column;
		gap: var(--space-1);
		min-width: 0;
	}
	.title {
		font-size: var(--text-md);
		font-weight: var(--weight-semibold);
		letter-spacing: var(--tracking-snug);
	}
	.description {
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.actions {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		flex: none;
	}
	.body {
		padding: var(--pad);
		flex: 1;
		min-width: 0;
	}
	.header + .body {
		padding-top: var(--space-4);
	}
	.pad-none .header + .body {
		padding-top: 0;
	}
	.footer {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		gap: var(--space-2);
		padding: var(--space-4) var(--pad);
		border-top: 1px solid var(--color-border-subtle);
		background: var(--color-surface-muted);
		border-radius: 0 0 var(--radius-xl) var(--radius-xl);
	}
	.pad-none .footer {
		padding: var(--space-3) var(--space-6);
	}
</style>
