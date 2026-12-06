<script lang="ts">
	import type { Snippet } from 'svelte';
	import { Alert, Button, Modal } from '@shop/ui';

	type Props = {
		open: boolean;
		title: string;
		description?: string;
		confirmLabel: string;
		danger?: boolean;
		busy?: boolean;
		/** Shown inside the dialog, such as the API's reason for refusing. */
		error?: string | null;
		onconfirm: () => void;
		children?: Snippet;
	};

	let {
		open = $bindable(),
		title,
		description,
		confirmLabel,
		danger = false,
		busy = false,
		error = null,
		onconfirm,
		children
	}: Props = $props();
</script>

<Modal bind:open {title} {description} size="sm">
	{#if children || error}
		<div class="body">
			{@render children?.()}
			{#if error}<Alert tone="danger">{error}</Alert>{/if}
		</div>
	{/if}
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (open = false)}>Cancel</Button>
		<Button variant={danger ? 'danger' : 'primary'} loading={busy} onclick={onconfirm}>{confirmLabel}</Button>
	{/snippet}
</Modal>

<style>
	.body {
		display: grid;
		gap: var(--space-4);
		font-size: var(--text-sm);
	}
</style>
