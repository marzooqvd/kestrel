<script lang="ts">
	import { Avatar, Menu, toast } from '@shop/ui';
	import ChevronDown from '@lucide/svelte/icons/chevron-down';
	import LogOut from '@lucide/svelte/icons/log-out';
	import PanelLeft from '@lucide/svelte/icons/panel-left';
	import { page } from '$app/state';
	import { sectionOf, sectionsFor } from '#lib/access.ts';
	import { api } from '#lib/api.ts';
	import BrandMark from '#lib/components/BrandMark.svelte';
	import { errorMessage } from '#lib/resource.svelte.ts';
	import { session } from '#lib/session.svelte.ts';

	let { children } = $props();

	// The root guard only renders this layout for a signed-in staff member. The user turns null for
	// one tick on sign-out, before the guard swaps this layout for the login page.
	const user = $derived(session.user);
	const fullName = $derived(user ? `${user.firstName} ${user.lastName}` : '');
	const nav = $derived(user ? sectionsFor(user.role) : []);
	const current = $derived(sectionOf(page.url.pathname));

	const stored = localStorage.getItem('admin.sidebar');
	let collapsed = $state(stored ? stored === 'collapsed' : window.innerWidth < 1100);
	$effect(() => localStorage.setItem('admin.sidebar', collapsed ? 'collapsed' : 'expanded'));
</script>

{#if user}
	<div class={['shell', { collapsed }]}>
		<aside class="sidebar">
			<div class="sidebar-inner">
				<a href="/" class="home" aria-label="Kestrel Admin, overview"><BrandMark {collapsed} /></a>
				<nav aria-label="Admin sections">
					<ul role="list">
						{#each nav as section (section.href)}
							<li>
								<a
									href={section.href}
									class="nav-link"
									aria-current={current === section ? 'page' : undefined}
									title={collapsed ? section.label : undefined}
								>
									<section.icon size={18} aria-hidden="true" />
									<span class={{ 'k-sr-only': collapsed }}>{section.label}</span>
								</a>
							</li>
						{/each}
					</ul>
				</nav>
			</div>
		</aside>

		<div class="main">
			<header class="topbar">
				<button
					type="button"
					class="toggle"
					aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
					aria-expanded={!collapsed}
					onclick={() => (collapsed = !collapsed)}
				>
					<PanelLeft size={18} aria-hidden="true" />
				</button>
				<span class="crumb">{current?.label ?? ''}</span>

				<Menu
					items={[
						{
							label: 'Sign out',
							icon: LogOut,
							onselect: () => api.logout().catch((e) => toast.error('Could not sign out', errorMessage(e)))
						}
					]}
				>
					{#snippet trigger(props)}
						<button type="button" class="user" {...props} aria-label="Account menu for {fullName}">
							<Avatar src={user.avatarUrl} name={fullName} size="sm" />
							<span class="who">
								<span class="name">{fullName}</span>
								<span class="role">{user.role === 'ADMIN' ? 'Admin' : 'Manager'}</span>
							</span>
							<ChevronDown size={16} aria-hidden="true" />
						</button>
					{/snippet}
					{#snippet header()}
						<p class="menu-name">{fullName}</p>
						<p class="subtle">{user.email}</p>
					{/snippet}
				</Menu>
			</header>

			<main class="content">
				{@render children()}
			</main>
		</div>
	</div>
{/if}

<style>
	.shell {
		--sidebar-w: 15rem;
		display: grid;
		grid-template-columns: var(--sidebar-w) minmax(0, 1fr);
		min-height: 100dvh;
		transition: grid-template-columns var(--duration-base) var(--ease-out);
	}
	.collapsed {
		--sidebar-w: 4.25rem;
	}

	.sidebar {
		border-right: 1px solid var(--color-border);
		background: var(--color-surface);
	}
	.sidebar-inner {
		position: sticky;
		top: 0;
		display: flex;
		flex-direction: column;
		gap: var(--space-4);
		height: 100dvh;
		padding: var(--space-4) var(--space-3);
		overflow: hidden;
	}
	.home {
		display: flex;
		align-items: center;
		height: 2.5rem;
		padding-inline: var(--space-2-5);
		border-radius: var(--radius-md);
		text-decoration: none;
		white-space: nowrap;
	}
	nav ul {
		display: grid;
		gap: var(--space-0-5);
	}
	.nav-link {
		display: flex;
		align-items: center;
		gap: var(--space-3);
		height: 2.375rem;
		padding-inline: var(--space-3);
		border-radius: var(--radius-md);
		color: var(--color-text-muted);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		text-decoration: none;
		white-space: nowrap;
		transition:
			background-color var(--duration-fast) var(--ease-out),
			color var(--duration-fast) var(--ease-out);
	}
	.nav-link :global(svg) {
		flex: none;
	}
	.nav-link:hover {
		background: var(--color-fill-hover);
		color: var(--color-text);
	}
	.nav-link[aria-current='page'] {
		background: var(--color-accent-subtle);
		color: var(--color-accent-text);
	}

	.main {
		display: flex;
		flex-direction: column;
		min-width: 0;
	}
	.topbar {
		position: sticky;
		top: 0;
		z-index: var(--z-sticky);
		display: flex;
		align-items: center;
		gap: var(--space-3);
		height: 3.5rem;
		padding-inline: var(--space-4) var(--space-6);
		border-bottom: 1px solid var(--color-border-subtle);
		background: color-mix(in srgb, var(--color-bg) 85%, transparent);
		backdrop-filter: saturate(1.4) blur(12px);
	}
	.toggle {
		display: grid;
		place-items: center;
		width: 2.25rem;
		height: 2.25rem;
		border-radius: var(--radius-md);
		color: var(--color-text-muted);
	}
	.toggle:hover {
		background: var(--color-fill-hover);
		color: var(--color-text);
	}
	.crumb {
		flex: 1;
		color: var(--color-text-muted);
		font-size: var(--text-sm);
	}
	.user {
		display: flex;
		align-items: center;
		gap: var(--space-2-5);
		height: 2.75rem;
		padding: 0 var(--space-2) 0 var(--space-1-5);
		border-radius: var(--radius-full);
		color: var(--color-text-subtle);
		text-align: start;
	}
	.user:hover,
	.user[aria-expanded='true'] {
		background: var(--color-fill-hover);
	}
	.who {
		display: grid;
		line-height: 1.2;
	}
	.name {
		color: var(--color-text);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.role {
		font-size: var(--text-xs);
	}
	.menu-name {
		font-weight: var(--weight-medium);
	}

	.content {
		width: 100%;
		max-width: 88rem;
		padding: var(--space-6) var(--space-6) var(--space-16);
	}
	@media (min-width: 1100px) {
		.content {
			padding-inline: var(--space-8);
		}
	}
	@media (max-width: 899px) {
		.who {
			display: none;
		}
	}
</style>
