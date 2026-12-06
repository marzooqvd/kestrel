<script module lang="ts">
	export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
	export type ButtonSize = 'sm' | 'md' | 'lg';
</script>

<script lang="ts">
	import type { Snippet } from 'svelte';
	import type { HTMLAnchorAttributes, HTMLButtonAttributes } from 'svelte/elements';
	import Spinner from './Spinner.svelte';

	type Common = {
		variant?: ButtonVariant;
		size?: ButtonSize;
		/** Shows a spinner, keeps the width, and blocks clicks. */
		loading?: boolean;
		/** Stretches to the container width. */
		full?: boolean;
		/** Square button for a single icon. Prefer IconButton, which also requires a label. */
		iconOnly?: boolean;
		children: Snippet;
	};
	type Props = Common &
		((HTMLButtonAttributes & { href?: undefined }) | (HTMLAnchorAttributes & { href: string }));

	let {
		variant = 'primary',
		size = 'md',
		loading = false,
		full = false,
		iconOnly = false,
		children,
		class: className,
		...rest
	}: Props = $props();

	const classes = $derived(['btn', variant, size, { full, loading, 'icon-only': iconOnly }, className]);
</script>

{#snippet content()}
	<span class="content">{@render children()}</span>
	{#if loading}
		<span class="spinner"><Spinner size={size === 'lg' ? 18 : 16} /></span>
	{/if}
{/snippet}

{#if rest.href !== undefined}
	<a {...rest as HTMLAnchorAttributes} class={classes} aria-busy={loading || undefined}>
		{@render content()}
	</a>
{:else}
	{@const attrs = rest as HTMLButtonAttributes}
	<button
		type="button"
		{...attrs}
		class={classes}
		disabled={attrs.disabled || loading}
		aria-busy={loading || undefined}
	>
		{@render content()}
	</button>
{/if}

<style>
	.btn {
		--h: var(--control-h-md);
		--px: var(--space-4);
		position: relative;
		display: inline-flex;
		align-items: center;
		justify-content: center;
		flex: none;
		height: var(--h);
		padding-inline: var(--px);
		border: 1px solid transparent;
		border-radius: var(--radius-md);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		line-height: 1;
		letter-spacing: var(--tracking-snug);
		white-space: nowrap;
		text-decoration: none;
		user-select: none;
		transition:
			background-color var(--duration-fast) var(--ease-out),
			border-color var(--duration-fast) var(--ease-out),
			color var(--duration-fast) var(--ease-out),
			box-shadow var(--duration-fast) var(--ease-out),
			transform var(--duration-instant) var(--ease-out);
	}
	.btn:not(:disabled):active {
		transform: translateY(0.5px) scale(0.99);
	}
	.btn:disabled,
	.btn[aria-disabled='true'] {
		opacity: 0.5;
		pointer-events: none;
	}
	.btn.loading {
		opacity: 1;
	}

	.content {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
	}
	.loading .content {
		visibility: hidden;
	}
	.spinner {
		position: absolute;
		inset: 0;
		display: grid;
		place-items: center;
	}

	.sm {
		--h: var(--control-h-sm);
		--px: var(--space-3);
		border-radius: var(--radius-sm);
		font-size: var(--text-xs);
	}
	.sm .content {
		gap: var(--space-1-5);
	}
	.lg {
		--h: var(--control-h-lg);
		--px: var(--space-6);
		font-size: var(--text-md);
		border-radius: var(--radius-lg);
	}
	.full {
		display: flex;
		flex: 1 1 auto;
		width: 100%;
	}
	.icon-only {
		width: var(--h);
		padding: 0;
	}

	.primary {
		background: var(--color-accent);
		color: var(--color-accent-fg);
		box-shadow:
			var(--shadow-xs),
			inset 0 1px 0 rgb(255 255 255 / 0.12);
	}
	.primary:hover {
		background: var(--color-accent-hover);
	}
	.primary:active {
		background: var(--color-accent-active);
	}

	.secondary {
		background: var(--color-surface);
		border-color: var(--color-border);
		color: var(--color-text);
		box-shadow: var(--shadow-xs);
	}
	.secondary:hover {
		background: var(--color-surface-muted);
		border-color: var(--color-border-strong);
	}

	.ghost {
		color: var(--color-text);
	}
	.ghost:hover {
		background: var(--color-fill-hover);
	}
	.ghost:active {
		background: var(--color-fill-active);
	}

	.danger {
		background: var(--color-danger);
		color: var(--color-danger-fg);
		box-shadow: var(--shadow-xs);
	}
	.danger:hover {
		background: var(--color-danger-hover);
	}

	.btn:focus-visible {
		box-shadow: var(--focus-ring);
	}
</style>
