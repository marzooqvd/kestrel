<script lang="ts">
	import type { Snippet } from 'svelte';
	import { Alert, Card } from '@shop/ui';

	type Props = {
		title: string;
		subtitle: string;
		/** A form-level error, such as wrong credentials. */
		error?: string;
		/** The link to the other auth page. */
		footer: Snippet;
		children: Snippet;
	};

	let { title, subtitle, error, footer, children }: Props = $props();
</script>

<div class="k-container page shell">
	<header class="head">
		<h1 class="page-title k-display">{title}</h1>
		<p class="muted">{subtitle}</p>
	</header>
	<Card padding="lg">
		{#if error}<div class="error"><Alert tone="danger">{error}</Alert></div>{/if}
		{@render children()}
	</Card>
	<p class="footer">{@render footer()}</p>
</div>

<style>
	.shell {
		max-width: 28rem;
	}
	.head {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		margin-bottom: var(--space-6);
		text-align: center;
	}
	.error {
		margin-bottom: var(--space-5);
	}
	.footer {
		margin-top: var(--space-6);
		font-size: var(--text-sm);
		text-align: center;
		color: var(--color-text-muted);
	}
	.footer :global(a) {
		color: var(--color-accent-text);
		font-weight: var(--weight-medium);
	}
</style>
