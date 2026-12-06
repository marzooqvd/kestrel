<script lang="ts">
	import DollarSign from '@lucide/svelte/icons/dollar-sign';
	import Inbox from '@lucide/svelte/icons/inbox';
	import Package from '@lucide/svelte/icons/package';
	import Pencil from '@lucide/svelte/icons/pencil';
	import Plus from '@lucide/svelte/icons/plus';
	import Search from '@lucide/svelte/icons/search';
	import ShoppingCart from '@lucide/svelte/icons/shopping-cart';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import Users from '@lucide/svelte/icons/users';
	import {
		Alert,
		Avatar,
		Badge,
		Breadcrumbs,
		Button,
		Card,
		Checkbox,
		Drawer,
		EmptyState,
		Field,
		IconButton,
		Input,
		Modal,
		Pagination,
		Popover,
		Price,
		ProductCard,
		ProductLayout,
		QuantityInput,
		Select,
		Skeleton,
		Spinner,
		StatCard,
		Switch,
		Table,
		Tabs,
		Textarea,
		formatMoney,
		toast,
		type TableColumn,
		type Tone
	} from '../lib';
	import type { OrderStatus, OrderSummary } from '@shop/api';
	import { sampleProduct, sampleRelated } from './sample-data';

	let modalOpen = $state(false);
	let drawerOpen = $state(false);
	let loading = $state(false);
	let email = $state('');
	let tab = $state('all');
	let page = $state(3);
	let qty = $state(2);
	let notify = $state(true);
	let terms = $state(false);
	let inWishlist = $state(false);

	const swatches = [
		['bg', 'Background'],
		['surface', 'Surface'],
		['surface-sunken', 'Sunken'],
		['border', 'Border'],
		['text-muted', 'Muted text'],
		['text', 'Text'],
		['accent', 'Accent'],
		['accent-subtle', 'Accent subtle'],
		['success', 'Success'],
		['warning', 'Warning'],
		['danger', 'Danger'],
		['info', 'Info']
	];
	const stone = [50, 100, 150, 200, 300, 400, 500, 600, 700, 800, 900, 950];
	const rust = [50, 100, 200, 300, 400, 500, 600, 700, 800, 900];

	const statusTone: Record<OrderStatus, Tone> = {
		PENDING_PAYMENT: 'warning',
		PAID: 'info',
		SHIPPED: 'accent',
		DELIVERED: 'success',
		CANCELLED: 'neutral',
		PARTIALLY_REFUNDED: 'warning',
		REFUNDED: 'neutral'
	};
	const orders: OrderSummary[] = [
		['PAID', 12900, 3, 'maya@shop.test'],
		['SHIPPED', 6800, 1, 'theo@shop.test'],
		['DELIVERED', 24150, 5, 'ines@shop.test'],
		['PENDING_PAYMENT', 3900, 1, 'sam@shop.test'],
		['REFUNDED', 5200, 2, 'lena@shop.test']
	].map(([status, totalCents, itemCount, customerEmail], i) => ({
		id: `o${i}`,
		number: 10482 - i,
		status: status as OrderStatus,
		totalCents: totalCents as number,
		currency: 'usd',
		itemCount: itemCount as number,
		customerEmail: customerEmail as string,
		createdAt: new Date(Date.UTC(2026, 11, 6 - i, 14, 20)).toISOString()
	}));
	const columns: TableColumn[] = [
		{ key: 'number', label: 'Order', width: '7rem' },
		{ key: 'customerEmail', label: 'Customer' },
		{ key: 'status', label: 'Status' },
		{ key: 'createdAt', label: 'Date' },
		{ key: 'totalCents', label: 'Total', align: 'end' },
		{ key: 'actions', label: '', align: 'end', width: '5.5rem' }
	];
	const label = (status: string) => status.charAt(0) + status.slice(1).toLowerCase().replaceAll('_', ' ');

	function fakeSave() {
		loading = true;
		setTimeout(() => {
			loading = false;
			toast.success('Changes saved', 'Your product is live on the storefront.');
		}, 1200);
	}

	const nav = ['Foundations', 'Actions', 'Forms', 'Feedback', 'Navigation', 'Data', 'Overlays', 'Commerce', 'Product page'];
	const anchor = (s: string) => s.toLowerCase().replaceAll(' ', '-');
</script>

<header class="topbar">
	<div class="k-container bar">
		<a href="/" class="brand">
			<svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
				<path d="M2 14 L12 5 L22 14 L16 12 L12 19 L8 12 Z" fill="currentColor" />
			</svg>
			<span class="k-display">Kestrel</span>
			<Badge size="sm">UI 0.1</Badge>
		</a>
		<nav aria-label="Sections">
			{#each nav as item (item)}<a href="#{anchor(item)}">{item}</a>{/each}
		</nav>
	</div>
</header>

<main class="k-container">
	<section class="hero">
		<p class="eyebrow">Design system</p>
		<h1 class="k-display">One quiet system for the storefront and the back office.</h1>
		<p class="lede">
			Warm stone neutrals, a single rust accent and Fraunces for display type. Every value is a token, every
			component lives in <code>@shop/ui</code>.
		</p>
	</section>

	<section id="foundations" class="section">
		<h2 class="section-title">Foundations</h2>
		<div class="swatches">
			{#each swatches as [token, name] (token)}
				<div class="swatch">
					<span class="chip" style:background="var(--color-{token})"></span>
					<span class="swatch-name">{name}</span>
					<code>--color-{token}</code>
				</div>
			{/each}
		</div>
		<div class="ramps">
			<div class="ramp">
				{#each stone as step (step)}<span style:background="var(--stone-{step})" title="stone-{step}"></span>{/each}
			</div>
			<div class="ramp">
				{#each rust as step (step)}<span style:background="var(--rust-{step})" title="rust-{step}"></span>{/each}
			</div>
		</div>
		<div class="type">
			<p class="k-display type-xl">Hand-thrown, made to last</p>
			<p class="k-display type-lg">Fraunces for display, Geist for everything else</p>
			<p class="type-body">
				Body copy sits at 15px with a generous 1.55 line height. Secondary text uses the muted tone so that the
				hierarchy reads at a glance, without leaning on weight.
			</p>
			<p class="type-meta">Caption · 12px · muted</p>
		</div>
	</section>

	<section id="actions" class="section">
		<h2 class="section-title">Actions</h2>
		<div class="row">
			<Button>Primary</Button>
			<Button variant="secondary">Secondary</Button>
			<Button variant="ghost">Ghost</Button>
			<Button variant="danger"><Trash2 size={16} aria-hidden="true" /> Delete</Button>
			<Button href="#product-page" variant="secondary">Link button</Button>
		</div>
		<div class="row">
			<Button size="sm">Small</Button>
			<Button size="md">Medium</Button>
			<Button size="lg">Large</Button>
			<Button {loading} onclick={fakeSave}>Save changes</Button>
			<Button disabled>Disabled</Button>
		</div>
		<div class="row">
			<IconButton icon={Pencil} label="Edit" variant="secondary" />
			<IconButton icon={Plus} label="Add" variant="primary" />
			<IconButton icon={Trash2} label="Delete" />
			<IconButton icon={Search} label="Search" size="sm" variant="secondary" />
			<IconButton icon={ShoppingCart} label="Cart" size="lg" />
		</div>
	</section>

	<section id="forms" class="section">
		<h2 class="section-title">Forms</h2>
		<div class="grid-2">
			<Card title="Create account" description="Field wires label, hint and error to the control.">
				<form class="form" onsubmit={(e) => e.preventDefault()}>
					<div class="grid-2 tight">
						<Field label="First name" required><Input placeholder="Maya" autocomplete="given-name" /></Field>
						<Field label="Last name" required><Input placeholder="Okafor" autocomplete="family-name" /></Field>
					</div>
					<Field label="Email" hint="We'll send the receipt here." required>
						<Input type="email" bind:value={email} placeholder="you@example.com" />
					</Field>
					<Field label="Password" error="Use at least 8 characters.">
						<Input type="password" value="short" />
					</Field>
					<Checkbox bind:checked={terms}>I agree to the terms of service</Checkbox>
				</form>
			</Card>
			<Card title="Product details">
				<div class="form">
					<Field label="Search">
						<Input placeholder="Search products">
							{#snippet leading()}<Search size={16} />{/snippet}
						</Input>
					</Field>
					<div class="grid-2 tight">
						<Field label="Price">
							<Input type="number" value="68.00">
								{#snippet leading()}${/snippet}
							</Input>
						</Field>
						<Field label="Category">
							<Select
								placeholder="Choose…"
								value="serveware"
								options={[
									{ value: 'serveware', label: 'Serveware' },
									{ value: 'cookware', label: 'Cookware' },
									{ value: 'lighting', label: 'Lighting' }
								]}
							/>
						</Field>
					</div>
					<Field label="Description" hint="Plain text. Line breaks are kept.">
						<Textarea rows={3} value="Thrown by hand in a small studio outside Porto." />
					</Field>
					<div class="row between">
						<Switch bind:checked={notify}>Visible on storefront</Switch>
						<QuantityInput bind:value={qty} max={10} size="sm" />
					</div>
					<Checkbox checked indeterminate description="3 of 5 variants selected">Variants</Checkbox>
				</div>
			</Card>
		</div>
	</section>

	<section id="feedback" class="section">
		<h2 class="section-title">Feedback</h2>
		<div class="stack">
			<Alert tone="info" title="Layout preview">Changes apply to every product without an override.</Alert>
			<Alert tone="success">Order #10482 was marked as shipped.</Alert>
			<Alert tone="warning" title="Low stock" onclose={() => {}}>Four products have five or fewer units left.</Alert>
			<Alert tone="danger" title="Payment failed">
				The card was declined. Ask the customer to try another card.
				{#snippet actions()}<Button size="sm" variant="secondary">View order</Button>{/snippet}
			</Alert>
		</div>
		<div class="row">
			<Badge>Draft</Badge>
			<Badge tone="accent">New</Badge>
			<Badge tone="success" dot>Active</Badge>
			<Badge tone="warning" dot>Low stock</Badge>
			<Badge tone="danger">Sold out</Badge>
			<Badge tone="info">Paid</Badge>
			<Spinner />
			<Spinner size={22} />
		</div>
		<div class="row">
			<Button variant="secondary" onclick={() => toast('Link copied')}>Toast</Button>
			<Button variant="secondary" onclick={() => toast.success('Added to cart', 'Hearth Stoneware Pitcher × 1')}
				>Success toast</Button
			>
			<Button variant="secondary" onclick={() => toast.error('Could not save', 'Slug is already taken.')}
				>Error toast</Button
			>
		</div>
		<Card padding="md" flat>
			<div class="skeleton-demo">
				<Skeleton width="4.5rem" height="5.5rem" radius="lg" />
				<div class="stack tight grow">
					<Skeleton width="40%" height="0.875rem" />
					<Skeleton width="70%" height="1.25rem" />
					<Skeleton width="25%" height="0.875rem" />
				</div>
			</div>
		</Card>
	</section>

	<section id="navigation" class="section">
		<h2 class="section-title">Navigation</h2>
		<Breadcrumbs items={[{ label: 'Home', href: '#' }, { label: 'Kitchen', href: '#' }, { label: 'Hearth Pitcher' }]} />
		<Tabs
			bind:value={tab}
			label="Order filters"
			items={[
				{ value: 'all', label: 'All orders', count: 128 },
				{ value: 'paid', label: 'Paid', count: 12 },
				{ value: 'shipped', label: 'Shipped' },
				{ value: 'refunded', label: 'Refunded' },
				{ value: 'archived', label: 'Archived', disabled: true }
			]}
		>
			{#snippet children(value)}
				<p class="muted">Showing <strong>{value}</strong> orders.</p>
			{/snippet}
		</Tabs>
		<Pagination bind:page totalPages={12} />
	</section>

	<section id="data" class="section">
		<h2 class="section-title">Data</h2>
		<div class="stats">
			<StatCard label="Revenue" value={formatMoney(4821950, 'usd')} icon={DollarSign} delta="+12.4%" trend="up" hint="vs last 30 days" />
			<StatCard label="Orders" value="1,284" icon={Package} delta="+3.1%" trend="up" hint="vs last 30 days" />
			<StatCard label="Customers" value="842" icon={Users} delta="−1.2%" trend="down" hint="vs last 30 days" />
		</div>
		<Card title="Recent orders" description="Header, cell and empty states are snippets." padding="none">
			{#snippet actions()}<Button size="sm" variant="secondary">Export</Button>{/snippet}
			<Table {columns} rows={orders} caption="Recent orders">
				{#snippet cell(order, column)}
					{#if column.key === 'number'}
						<span class="strong">#{order.number}</span>
					{:else if column.key === 'customerEmail'}
						<span class="customer">
							<Avatar name={order.customerEmail} size="sm" />
							{order.customerEmail}
						</span>
					{:else if column.key === 'status'}
						<Badge tone={statusTone[order.status]} dot>{label(order.status)}</Badge>
					{:else if column.key === 'createdAt'}
						<span class="muted">{new Date(order.createdAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric' })}</span>
					{:else if column.key === 'totalCents'}
						<Price cents={order.totalCents} currency={order.currency} size="sm" />
					{:else}
						<IconButton icon={Pencil} label="Edit order {order.number}" size="sm" />
					{/if}
				{/snippet}
			</Table>
		</Card>
		<div class="grid-2">
			<Card flat padding="none">
				<EmptyState icon={Inbox} title="No orders yet" description="When customers check out, their orders show up here.">
					{#snippet actions()}<Button size="sm" variant="secondary">Share store link</Button>{/snippet}
				</EmptyState>
			</Card>
			<Card flat>
				<div class="stack">
					<div class="row">
						<Avatar name="Maya Okafor" size="xs" />
						<Avatar name="Maya Okafor" size="sm" />
						<Avatar name="Theo Lindqvist" />
						<Avatar name="Ines Duarte" size="lg" />
						<Avatar name="Sam Park" size="xl" />
					</div>
					<div class="row prices">
						<Price cents={6800} currency="usd" size="sm" />
						<Price cents={6800} currency="usd" />
						<Price cents={129900} currency="eur" locale="de-DE" size="lg" />
						<Price cents={4500} currency="jpy" size="lg" />
						<Price cents={6800} currency="usd" size="xl" />
					</div>
				</div>
			</Card>
		</div>
	</section>

	<section id="overlays" class="section">
		<h2 class="section-title">Overlays</h2>
		<div class="row">
			<Button variant="secondary" onclick={() => (modalOpen = true)}>Open modal</Button>
			<Button variant="secondary" onclick={() => (drawerOpen = true)}>Open drawer</Button>
			<Popover variant="secondary">
				{#snippet trigger()}Open popover{/snippet}
				<p class="strong">Ada Lovelace</p>
				<p>ada@shop.test</p>
			</Popover>
		</div>
		<Modal bind:open={modalOpen} title="Refund order #10482" description="The refund settles once Stripe confirms it.">
			<div class="form">
				<Field label="Amount">
					<Input value="68.00">{#snippet leading()}${/snippet}</Input>
				</Field>
				<Field label="Reason" hint="Optional. Visible to staff only."><Textarea rows={3} /></Field>
			</div>
			{#snippet footer()}
				<Button variant="ghost" onclick={() => (modalOpen = false)}>Cancel</Button>
				<Button variant="danger" onclick={() => (modalOpen = false)}>Refund $68.00</Button>
			{/snippet}
		</Modal>
		<Drawer bind:open={drawerOpen} title="Your cart" description="2 items">
			<div class="stack">
				{#each sampleRelated.slice(0, 2) as item (item.id)}
					<div class="cart-line">
						<img src={item.imageUrl} alt="" />
						<div class="grow">
							<p class="strong">{item.name}</p>
							<Price cents={item.priceCents} currency={item.currency} size="sm" />
						</div>
						<QuantityInput value={1} size="sm" />
					</div>
				{/each}
			</div>
			{#snippet footer()}
				<Button full size="lg">Checkout · {formatMoney(7600, 'usd')}</Button>
			{/snippet}
		</Drawer>
	</section>

	<section id="commerce" class="section">
		<h2 class="section-title">Commerce</h2>
		<div class="products">
			{#each sampleRelated.slice(0, 4) as product (product.id)}
				<ProductCard {product} href="#product-page" />
			{/each}
		</div>
	</section>

	<section id="product-page" class="section">
		<h2 class="section-title">Product page</h2>
		<p class="muted intro">
			<code>ProductLayout</code> renders <code>product.layout</code> on a 12-column grid. Half blocks sit side by
			side once the layout is at least 900px wide.
		</p>
		<div class="product-frame">
			<ProductLayout
				product={sampleProduct}
				related={sampleRelated}
				{inWishlist}
				productHref={() => '#product-page'}
				onAddToCart={(quantity) =>
					new Promise<void>((resolve) =>
						setTimeout(() => {
							toast.success('Added to cart', `${sampleProduct.name} × ${quantity}`);
							resolve();
						}, 700)
					)}
				onToggleWishlist={() => (inWishlist = !inWishlist)}
			/>
		</div>
	</section>
</main>

<footer class="k-container footer">
	<p>Kestrel UI · Svelte 5 · tokens in <code>src/lib/styles/tokens.css</code></p>
</footer>

<style>
	.topbar {
		position: sticky;
		top: 0;
		z-index: var(--z-sticky);
		background: color-mix(in srgb, var(--color-bg) 82%, transparent);
		backdrop-filter: saturate(1.4) blur(12px);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.bar {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-6);
		height: 3.75rem;
	}
	.brand {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		text-decoration: none;
		font-size: var(--text-xl);
		color: var(--color-text);
	}
	.brand svg {
		color: var(--color-accent);
	}
	.topbar nav {
		display: flex;
		gap: var(--space-5);
		overflow-x: auto;
		scrollbar-width: none;
		font-size: var(--text-sm);
	}
	.topbar nav a {
		color: var(--color-text-muted);
		text-decoration: none;
		white-space: nowrap;
	}
	.topbar nav a:hover {
		color: var(--color-text);
	}
	@media (max-width: 899px) {
		.topbar nav {
			display: none;
		}
	}

	.hero {
		padding: var(--space-20) 0 var(--space-12);
		max-width: 50rem;
	}
	.eyebrow {
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-accent-text);
	}
	.hero h1 {
		margin-top: var(--space-4);
		font-size: clamp(var(--text-4xl), 6vw, var(--text-6xl));
		line-height: 1.04;
		font-weight: 400;
	}
	.lede {
		margin-top: var(--space-6);
		max-width: 38rem;
		font-size: var(--text-lg);
		color: var(--color-text-muted);
	}
	code {
		font-family: var(--font-mono);
		font-size: 0.86em;
		padding: 0.1em 0.35em;
		border-radius: var(--radius-xs);
		background: var(--color-surface-sunken);
		color: var(--color-text);
	}

	.section {
		display: flex;
		flex-direction: column;
		gap: var(--space-6);
		padding: var(--space-12) 0;
		border-top: 1px solid var(--color-border);
		scroll-margin-top: 3.75rem;
	}
	.section-title {
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		letter-spacing: var(--tracking-wide);
		text-transform: uppercase;
		color: var(--color-text-muted);
	}

	.swatches {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(10rem, 1fr));
		gap: var(--space-4);
	}
	.swatch {
		display: flex;
		flex-direction: column;
		gap: var(--space-1);
	}
	.chip {
		height: 4rem;
		border-radius: var(--radius-lg);
		box-shadow: inset 0 0 0 1px rgb(0 0 0 / 0.07);
		margin-bottom: var(--space-1);
	}
	.swatch-name {
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.swatch code {
		align-self: flex-start;
		font-size: var(--text-2xs);
		color: var(--color-text-muted);
	}
	.ramps {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
	}
	.ramp {
		display: flex;
		height: 2.25rem;
		border-radius: var(--radius-lg);
		overflow: hidden;
		box-shadow: inset 0 0 0 1px rgb(0 0 0 / 0.05);
	}
	.ramp span {
		flex: 1;
	}
	.type {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
		max-width: 44rem;
	}
	.type-xl {
		font-size: var(--text-5xl);
		line-height: 1.05;
		font-weight: 400;
	}
	.type-lg {
		font-size: var(--text-2xl);
		color: var(--color-text-muted);
	}
	.type-meta {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}

	.row {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		gap: var(--space-3);
	}
	.between {
		justify-content: space-between;
	}
	.stack {
		display: flex;
		flex-direction: column;
		gap: var(--space-3);
	}
	.tight {
		gap: var(--space-2);
	}
	.grow {
		flex: 1;
		min-width: 0;
	}
	.grid-2 {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(22rem, 100%), 1fr));
		gap: var(--space-6);
		align-items: start;
	}
	.grid-2.tight {
		grid-template-columns: repeat(auto-fit, minmax(min(10rem, 100%), 1fr));
		gap: var(--space-4);
	}
	.form {
		display: flex;
		flex-direction: column;
		gap: var(--space-5);
	}
	.skeleton-demo {
		display: flex;
		gap: var(--space-4);
		align-items: center;
	}
	.muted {
		color: var(--color-text-muted);
	}
	.strong {
		font-weight: var(--weight-medium);
	}
	.customer {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2-5);
	}
	.stats {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
		gap: var(--space-4);
	}
	.prices {
		gap: var(--space-6);
		align-items: baseline;
	}
	.cart-line {
		display: flex;
		align-items: center;
		gap: var(--space-3);
	}
	.cart-line img {
		width: 3.5rem;
		aspect-ratio: 4 / 5;
		object-fit: cover;
		border-radius: var(--radius-md);
	}
	.products {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-8) var(--space-4);
	}
	@media (min-width: 900px) {
		.products {
			grid-template-columns: repeat(4, minmax(0, 1fr));
			gap: var(--space-10) var(--space-5);
		}
	}
	.intro {
		max-width: 40rem;
		margin-top: calc(var(--space-2) * -1);
	}
	.product-frame {
		--product-sticky-top: calc(3.75rem + var(--space-6));
		padding-top: var(--space-4);
	}
	.footer {
		padding-block: var(--space-10);
		border-top: 1px solid var(--color-border);
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
</style>
