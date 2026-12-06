<script lang="ts">
	import ChevronDown from '@lucide/svelte/icons/chevron-down';
	import Heart from '@lucide/svelte/icons/heart';
	import Menu from '@lucide/svelte/icons/menu';
	import Search from '@lucide/svelte/icons/search';
	import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
	import User from '@lucide/svelte/icons/user';
	import type { Category } from '@shop/api';
	import { Avatar, Button, Drawer, IconButton, Input, Popover } from '@shop/ui';
	import { afterNavigate, goto } from '$app/navigation';
	import { page } from '$app/state';
	import { cart, isStaff, logout, session, ui, wishlist } from '#lib/state.svelte.ts';

	let { categories }: { categories: Category[] } = $props();

	const ADMIN_URL = import.meta.env.VITE_ADMIN_URL || 'http://localhost:5174';
	let menuOpen = $state(false);
	afterNavigate(() => (menuOpen = false));

	let headerHeight = $state(0);
	$effect(() => document.documentElement.style.setProperty('--site-header-h', `${headerHeight}px`));

	const user = $derived(session.user);
	const query = $derived(page.url.pathname.startsWith('/shop') ? (page.url.searchParams.get('q') ?? '') : '');
	const plural = (n: number, word: string) => `${n} ${word}${n === 1 ? '' : 's'}`;

	function search(event: SubmitEvent) {
		event.preventDefault();
		const q = String(new FormData(event.currentTarget as HTMLFormElement).get('q') ?? '').trim();
		goto(q ? `/shop?q=${encodeURIComponent(q)}` : '/shop');
	}
</script>

<header class="header" bind:offsetHeight={headerHeight}>
	<div class="k-container bar">
		<span class="menu-button">
			<IconButton icon={Menu} label="Menu" onclick={() => (menuOpen = true)} />
		</span>
		<a href="/" class="logo k-display" aria-label="Kestrel home">Kestrel</a>

		<form class="search" role="search" onsubmit={search}>
			<Input type="search" name="q" value={query} placeholder="Search products" aria-label="Search products">
				{#snippet leading()}<Search size={16} aria-hidden="true" />{/snippet}
			</Input>
		</form>

		<div class="actions">
			<span class="count-wrap">
				<IconButton icon={Heart} href="/wishlist" label="Wishlist, {plural(wishlist.items.length, 'item')}" />
				{#if wishlist.items.length}<span class="count" aria-hidden="true">{wishlist.items.length}</span>{/if}
			</span>
			<span class="count-wrap">
				<IconButton
					icon={ShoppingBag}
					label="Cart, {plural(cart.cart.itemCount, 'item')}"
					onclick={() => (ui.cartOpen = true)}
				/>
				{#if cart.cart.itemCount}<span class="count" aria-hidden="true">{cart.cart.itemCount}</span>{/if}
			</span>
			{#if user}
				<Popover align="end" label="Account menu for {user.firstName}">
					{#snippet trigger()}<Avatar src={user.avatarUrl} name="{user.firstName} {user.lastName}" size="sm" />{/snippet}
					<div class="account-head">
						<p class="account-name">{user.firstName} {user.lastName}</p>
						<p class="account-email">{user.email}</p>
					</div>
					<nav aria-label="Account" class="menu">
						<a href="/account">Profile</a>
						<a href="/account/orders">Orders</a>
						<a href="/wishlist">Wishlist</a>
						<a href="/account/cards">Saved cards</a>
						<a href="/account/privacy">Privacy</a>
						{#if isStaff(user)}<a href={ADMIN_URL}>Admin dashboard</a>{/if}
						<button type="button" onclick={logout}>Sign out</button>
					</nav>
				</Popover>
			{:else}
				<Button variant="ghost" href="/login?redirect={encodeURIComponent(page.url.pathname + page.url.search)}" class="sign-in">
					<User size={18} aria-hidden="true" /><span class="sign-in-text">Sign in</span>
				</Button>
			{/if}
		</div>
	</div>

	<nav class="categories" aria-label="Shop by category">
		<div class="k-container">
			<ul role="list" class="category-list">
				<li><Button variant="ghost" size="sm" href="/shop">Shop all</Button></li>
				{#each categories as category (category.id)}
					<li>
						{#if category.children.length}
							<Popover size="sm">
								{#snippet trigger()}{category.name}<ChevronDown size={14} aria-hidden="true" />{/snippet}
								<div class="mega">
									<div class="mega-links">
										<a class="mega-all" href="/shop/{category.slug}">Shop all {category.name}</a>
										<ul role="list">
											{#each category.children as sub (sub.id)}
												<li><a href="/shop/{category.slug}/{sub.slug}">{sub.name}</a></li>
											{/each}
										</ul>
									</div>
									{#if category.imageUrl}<img class="mega-image" src={category.imageUrl} alt="" />{/if}
								</div>
							</Popover>
						{:else}
							<Button variant="ghost" size="sm" href="/shop/{category.slug}">{category.name}</Button>
						{/if}
					</li>
				{/each}
			</ul>
		</div>
	</nav>
</header>

<Drawer bind:open={menuOpen} side="left" title="Menu">
	<nav aria-label="Shop by category" class="drawer-nav">
		<a href="/shop" class="drawer-link">Shop all</a>
		{#each categories as category (category.id)}
			{#if category.children.length}
				<details>
					<summary class="drawer-link">{category.name}<ChevronDown size={16} aria-hidden="true" /></summary>
					<ul role="list">
						<li><a href="/shop/{category.slug}">All {category.name}</a></li>
						{#each category.children as sub (sub.id)}
							<li><a href="/shop/{category.slug}/{sub.slug}">{sub.name}</a></li>
						{/each}
					</ul>
				</details>
			{:else}
				<a href="/shop/{category.slug}" class="drawer-link">{category.name}</a>
			{/if}
		{/each}
	</nav>
	<hr />
	<nav aria-label="Account" class="drawer-nav">
		{#if user}
			<a href="/account" class="drawer-link">Your account</a>
			<a href="/account/orders" class="drawer-link">Orders</a>
			<a href="/wishlist" class="drawer-link">Wishlist</a>
			{#if isStaff(user)}<a href={ADMIN_URL} class="drawer-link">Admin dashboard</a>{/if}
			<button type="button" class="drawer-link" onclick={logout}>Sign out</button>
		{:else}
			<a href="/login" class="drawer-link">Sign in</a>
			<a href="/register" class="drawer-link">Create an account</a>
		{/if}
	</nav>
</Drawer>

<style>
	.header {
		position: sticky;
		top: 0;
		z-index: var(--z-sticky);
		background: var(--color-surface-glass);
		backdrop-filter: saturate(1.4) blur(12px);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.bar {
		display: grid;
		grid-template-columns: auto 1fr auto;
		grid-template-areas:
			'menu logo actions'
			'search search search';
		align-items: center;
		column-gap: var(--space-2);
		row-gap: var(--space-2);
		padding-block: var(--space-2) var(--space-3);
	}
	.menu-button {
		grid-area: menu;
		margin-left: calc(-1 * var(--space-2));
	}
	.logo {
		grid-area: logo;
		justify-self: start;
		font-size: var(--text-2xl);
		line-height: 1;
		color: var(--color-text);
		text-decoration: none;
		border-radius: var(--radius-sm);
	}
	.search {
		grid-area: search;
		min-width: 0;
	}
	.actions {
		grid-area: actions;
		display: flex;
		align-items: center;
		gap: var(--space-0-5);
		margin-right: calc(-1 * var(--space-2));
	}
	.count-wrap {
		position: relative;
		display: inline-flex;
	}
	.count {
		position: absolute;
		top: 1px;
		right: 1px;
		min-width: 1.125rem;
		height: 1.125rem;
		padding-inline: 0.3rem;
		border-radius: var(--radius-full);
		background: var(--color-accent);
		color: var(--color-accent-fg);
		font-size: var(--text-2xs);
		font-weight: var(--weight-semibold);
		line-height: 1.125rem;
		text-align: center;
		pointer-events: none;
	}
	.sign-in-text {
		display: none;
	}
	.categories {
		display: none;
	}

	.account-head {
		padding: var(--space-2) var(--space-2-5) var(--space-2-5);
		border-bottom: 1px solid var(--color-border-subtle);
		margin-bottom: var(--space-1);
	}
	.account-name {
		font-size: var(--text-sm);
		font-weight: var(--weight-semibold);
	}
	.account-email {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.menu {
		display: flex;
		flex-direction: column;
	}
	.menu a,
	.menu button {
		display: block;
		padding: var(--space-2) var(--space-2-5);
		border-radius: var(--radius-sm);
		font-size: var(--text-sm);
		text-align: left;
		text-decoration: none;
	}
	.menu a:hover,
	.menu button:hover {
		background: var(--color-fill-hover);
	}
	.menu button {
		margin-top: var(--space-1);
		border-top: 1px solid var(--color-border-subtle);
		border-radius: 0 0 var(--radius-sm) var(--radius-sm);
		color: var(--color-text-muted);
	}

	.mega {
		display: flex;
		gap: var(--space-4);
		padding: var(--space-2);
	}
	.mega-links {
		display: flex;
		flex-direction: column;
		gap: var(--space-1);
		min-width: 12rem;
	}
	.mega a {
		display: block;
		padding: var(--space-1-5) var(--space-2);
		border-radius: var(--radius-sm);
		font-size: var(--text-sm);
		text-decoration: none;
	}
	.mega a:hover {
		background: var(--color-fill-hover);
	}
	.mega .mega-all {
		font-weight: var(--weight-semibold);
	}
	.mega-image {
		width: 10rem;
		aspect-ratio: 4 / 5;
		object-fit: cover;
		border-radius: var(--radius-md);
	}

	.drawer-nav {
		display: flex;
		flex-direction: column;
		margin-inline: calc(-1 * var(--space-2));
	}
	.drawer-link {
		display: flex;
		align-items: center;
		justify-content: space-between;
		min-height: 2.75rem;
		padding-inline: var(--space-2);
		border-radius: var(--radius-sm);
		font-weight: var(--weight-medium);
		text-decoration: none;
		cursor: pointer;
		list-style: none;
	}
	.drawer-link::-webkit-details-marker {
		display: none;
	}
	.drawer-link:hover {
		background: var(--color-fill-hover);
	}
	details[open] > summary :global(svg) {
		rotate: 180deg;
	}
	details ul {
		padding: 0 0 var(--space-2) var(--space-4);
	}
	details li a {
		display: block;
		padding: var(--space-2);
		color: var(--color-text-muted);
		text-decoration: none;
	}
	hr {
		margin-block: var(--space-3);
	}

	@media (min-width: 900px) {
		.bar {
			grid-template-columns: auto minmax(0, 32rem) 1fr;
			grid-template-areas: 'logo search actions';
			column-gap: var(--space-8);
			padding-block: var(--space-3);
		}
		.menu-button {
			display: none;
		}
		.actions {
			justify-self: end;
		}
		.sign-in-text {
			display: inline;
		}
		.categories {
			display: block;
			border-top: 1px solid var(--color-border-subtle);
		}
		.category-list {
			display: flex;
			flex-wrap: wrap;
			gap: var(--space-1);
			padding-block: var(--space-1);
		}
		.category-list > li:first-child {
			margin-left: calc(-1 * var(--space-3));
		}
	}
</style>
