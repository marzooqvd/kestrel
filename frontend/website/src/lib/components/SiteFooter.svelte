<script lang="ts">
	import type { Category } from '@shop/api';
	import { session } from '#lib/state.svelte.ts';

	let { categories }: { categories: Category[] } = $props();
</script>

<footer class="footer">
	<div class="k-container columns">
		<div class="brand">
			<a href="/" class="logo k-display">Kestrel</a>
			<p>Well-made everyday goods, chosen to be used daily and kept for years.</p>
		</div>
		<nav aria-labelledby="footer-shop">
			<h2 id="footer-shop">Shop</h2>
			<ul role="list">
				<li><a href="/shop">New arrivals</a></li>
				{#each categories as category (category.id)}
					<li><a href="/shop/{category.slug}">{category.name}</a></li>
				{/each}
			</ul>
		</nav>
		<nav aria-labelledby="footer-account">
			<h2 id="footer-account">Account</h2>
			<ul role="list">
				{#if session.user}
					<li><a href="/account">Your account</a></li>
				{:else}
					<li><a href="/login">Sign in</a></li>
					<li><a href="/register">Create an account</a></li>
				{/if}
				<li><a href="/account/orders">Order history</a></li>
				<li><a href="/wishlist">Wishlist</a></li>
				<li><a href="/cart">Cart</a></li>
			</ul>
		</nav>
		<div>
			<h2>Help</h2>
			<ul role="list">
				<li><a href="/account/orders">Track an order</a></li>
				<li><a href="/account/privacy">Privacy and your data</a></li>
				<li><a href="mailto:hello@kestrel.example">hello@kestrel.example</a></li>
			</ul>
		</div>
	</div>
	<div class="k-container legal">
		<p>© {new Date().getFullYear()} Kestrel. A demo store: no real orders ship.</p>
		<p>Payments are processed securely by Stripe.</p>
	</div>
</footer>

<style>
	.footer {
		margin-top: var(--space-24);
		padding-top: var(--space-12);
		background: var(--color-surface-inverse);
		color: var(--color-text-inverse-muted);
		font-size: var(--text-sm);
	}
	.columns {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-8) var(--space-6);
		padding-bottom: var(--space-10);
	}
	.brand {
		grid-column: 1 / -1;
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
		max-width: 22rem;
	}
	.logo {
		font-size: var(--text-3xl);
		line-height: 1;
		color: var(--color-text-inverse);
		text-decoration: none;
	}
	h2 {
		margin-bottom: var(--space-3);
		font-size: var(--text-xs);
		font-weight: var(--weight-semibold);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-text-inverse);
	}
	ul {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
	}
	a {
		text-decoration: none;
		border-radius: var(--radius-xs);
		overflow-wrap: anywhere;
	}
	a:hover {
		color: var(--color-text-inverse);
		text-decoration: underline;
	}
	.legal {
		display: flex;
		flex-wrap: wrap;
		justify-content: space-between;
		gap: var(--space-2) var(--space-6);
		padding-block: var(--space-5);
		border-top: 1px solid rgb(255 255 255 / 0.1);
		font-size: var(--text-xs);
		color: var(--color-text-inverse-subtle);
	}
	@media (min-width: 900px) {
		.columns {
			grid-template-columns: 2fr 1fr 1fr 1fr;
		}
		.brand {
			grid-column: auto;
		}
	}
</style>
