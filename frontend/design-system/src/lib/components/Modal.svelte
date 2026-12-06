<script lang="ts">
	import type { Snippet } from 'svelte';
	import X from '@lucide/svelte/icons/x';
	import IconButton from './IconButton.svelte';

	type Props = {
		open?: boolean;
		title: string;
		description?: string;
		size?: 'sm' | 'md' | 'lg';
		/** Where the panel sits. Drawer uses left and right. */
		placement?: 'center' | 'left' | 'right';
		/** Clicking the dimmed backdrop closes. Off for forms where a stray click would lose input. */
		dismissible?: boolean;
		onclose?: () => void;
		footer?: Snippet;
		class?: string;
		children?: Snippet;
	};

	const uid = $props.id();
	let {
		open = $bindable(false),
		title,
		description,
		size = 'md',
		placement = 'center',
		dismissible = true,
		onclose,
		footer,
		class: className,
		children
	}: Props = $props();

	let dialog: HTMLDialogElement;

	// The native modal dialog gives us the focus trap, Escape, inert background and top layer.
	$effect(() => {
		if (open && !dialog.open) dialog.showModal();
		else if (!open && dialog.open) dialog.close();
	});

	function handleClose() {
		open = false;
		onclose?.();
	}

	function handleClick(event: MouseEvent) {
		if (dismissible && event.target === dialog) dialog.close();
	}
</script>

<dialog
	bind:this={dialog}
	class={['dialog', size, placement, className]}
	aria-labelledby="{uid}-title"
	aria-describedby={description ? `${uid}-description` : undefined}
	onclose={handleClose}
	onclick={handleClick}
>
	<div class="panel">
		<header class="header">
			<div class="heading">
				<h2 id="{uid}-title" class="title">{title}</h2>
				{#if description}<p id="{uid}-description" class="description">{description}</p>{/if}
			</div>
			<IconButton icon={X} label="Close" size="sm" onclick={() => dialog.close()} />
		</header>
		{#if children}<div class="body">{@render children()}</div>{/if}
		{#if footer}<footer class="footer">{@render footer()}</footer>{/if}
	</div>
</dialog>

<style>
	.dialog {
		--enter: translateY(12px) scale(0.98);
		position: fixed;
		max-width: calc(100vw - 2rem);
		max-height: calc(100dvh - 2rem);
		margin: auto;
		padding: 0;
		border: 0;
		border-radius: var(--radius-xl);
		background: var(--color-surface);
		color: var(--color-text);
		box-shadow: var(--shadow-xl);
		overflow: hidden;
		opacity: 0;
		transform: var(--enter);
		transition:
			opacity var(--duration-base) var(--ease-out),
			transform var(--duration-base) var(--ease-out),
			overlay var(--duration-base) allow-discrete,
			display var(--duration-base) allow-discrete;
	}
	.dialog[open] {
		opacity: 1;
		transform: none;
	}
	@starting-style {
		.dialog[open] {
			opacity: 0;
			transform: var(--enter);
		}
	}
	.dialog::backdrop {
		background: transparent;
		backdrop-filter: blur(0);
		transition:
			background-color var(--duration-base) var(--ease-out),
			backdrop-filter var(--duration-base) var(--ease-out),
			overlay var(--duration-base) allow-discrete,
			display var(--duration-base) allow-discrete;
	}
	.dialog[open]::backdrop {
		background: var(--color-overlay);
		backdrop-filter: blur(2px);
	}
	@starting-style {
		.dialog[open]::backdrop {
			background: transparent;
			backdrop-filter: blur(0);
		}
	}

	.sm {
		width: 26rem;
	}
	.md {
		width: 34rem;
	}
	.lg {
		width: 48rem;
	}

	.left,
	.right {
		--enter: translateX(var(--from));
		width: 26rem;
		height: 100dvh;
		max-height: 100dvh;
		max-width: calc(100vw - 3rem);
		margin: 0;
		border-radius: 0;
	}
	.right {
		--from: 100%;
		margin-left: auto;
	}
	.left {
		--from: -100%;
	}
	.lg.left,
	.lg.right {
		width: 36rem;
	}

	.panel {
		display: flex;
		flex-direction: column;
		max-height: inherit;
		height: 100%;
	}
	.header {
		display: flex;
		align-items: flex-start;
		justify-content: space-between;
		gap: var(--space-4);
		padding: var(--space-5) var(--space-5) var(--space-4) var(--space-6);
	}
	.heading {
		display: flex;
		flex-direction: column;
		gap: var(--space-1);
		padding-top: var(--space-1);
	}
	.title {
		font-size: var(--text-lg);
		font-weight: var(--weight-semibold);
	}
	.description {
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.body {
		flex: 1;
		overflow-y: auto;
		padding: 0 var(--space-6) var(--space-6);
	}
	.footer {
		display: flex;
		justify-content: flex-end;
		gap: var(--space-2);
		padding: var(--space-4) var(--space-6);
		border-top: 1px solid var(--color-border-subtle);
		background: var(--color-surface-muted);
	}
</style>
