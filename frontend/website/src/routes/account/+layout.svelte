<script lang="ts">
	import { page } from '$app/state';
	import { logout, session } from '#lib/state.svelte.ts';

	let { children } = $props();

	const links = [
		{ href: '/account', label: 'Profile' },
		{ href: '/account/orders', label: 'Orders' },
		{ href: '/account/cards', label: 'Saved cards' },
		{ href: '/account/privacy', label: 'Privacy' }
	];
	const isCurrent = (href: string) =>
		href === '/account' ? page.url.pathname === href : page.url.pathname.startsWith(href);
</script>

<div class="k-container page">
	<header class="page-head">
		<h1 class="page-title k-display">Your account</h1>
		{#if session.user}<p class="muted">Signed in as {session.user.email}</p>{/if}
	</header>
	<div class="layout">
		<nav aria-label="Account sections" class="side">
			<ul role="list">
				{#each links as link (link.href)}
					<li><a href={link.href} aria-current={isCurrent(link.href) ? 'page' : undefined}>{link.label}</a></li>
				{/each}
				<li class="sign-out"><button type="button" onclick={logout}>Sign out</button></li>
			</ul>
		</nav>
		<div class="content">
			<!-- Sign-out clears the user a moment before navigating away, so pages never render without one. -->
			{#if session.user}{@render children()}{/if}
		</div>
	</div>
</div>

<style>
	.layout {
		display: grid;
		grid-template-columns: minmax(0, 1fr);
		gap: var(--space-8);
	}
	.side ul {
		display: flex;
		gap: var(--space-1);
		overflow-x: auto;
		margin-inline: calc(-1 * var(--space-5));
		padding: var(--space-0-5) var(--space-5);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.side a,
	.side button {
		display: block;
		padding: var(--space-2) var(--space-3);
		border-radius: var(--radius-sm);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		white-space: nowrap;
		text-decoration: none;
		color: var(--color-text-muted);
	}
	.side a:hover,
	.side button:hover {
		background: var(--color-fill-hover);
		color: var(--color-text);
	}
	.side a[aria-current='page'] {
		background: var(--color-accent-subtle);
		color: var(--color-accent-text);
	}
	.content {
		display: flex;
		flex-direction: column;
		gap: var(--space-6);
		min-width: 0;
	}
	@media (min-width: 900px) {
		.layout {
			grid-template-columns: 13rem minmax(0, 1fr);
			gap: var(--space-12);
		}
		.side ul {
			flex-direction: column;
			margin: 0;
			padding: 0;
			border: 0;
		}
		.sign-out {
			margin-top: var(--space-3);
			padding-top: var(--space-3);
			border-top: 1px solid var(--color-border-subtle);
		}
		.side button {
			width: 100%;
			text-align: left;
		}
	}
</style>
