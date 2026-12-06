<script lang="ts">
	import type { OrderDetail, OrderItem, OrderStatus, Refund } from '@shop/api';
	import { Alert, Badge, Button, Card, ProductImage, Skeleton, Spinner, Table, formatMoney, toast } from '@shop/ui';
	import Undo2 from '@lucide/svelte/icons/undo-2';
	import { page } from '$app/state';
	import { api } from '#lib/api.ts';
	import { formatDateTime } from '#lib/format.ts';
	import { hasPendingRefund, refundableCents, refundStatuses, transitions } from '#lib/orders.ts';
	import { errorMessage } from '#lib/resource.svelte.ts';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import OrderStatusBadge from '#lib/components/OrderStatusBadge.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import RefundDialog from '#lib/components/RefundDialog.svelte';

	const POLL_MS = 2000;
	const MAX_POLLS = 45; // about 90 seconds, after which the webhook is probably not coming soon

	let order = $state<OrderDetail>();
	let loadError = $state<string | null>(null);
	let polls = $state(0);

	async function load(id: string) {
		loadError = null;
		try {
			order = await api.admin.orders.get(id);
		} catch (e) {
			loadError = errorMessage(e);
		}
	}
	$effect(() => {
		load(page.params.id!);
	});

	const money = (cents: number) => formatMoney(cents, order?.currency ?? 'usd');
	const refundable = $derived(order ? refundableCents(order) : 0);
	const pending = $derived(order ? hasPendingRefund(order) : false);

	// A pending refund settles when Stripe's webhook arrives, so re-read the order until none is pending.
	$effect(() => {
		if (!order || !pending || polls >= MAX_POLLS) return;
		const before = order;
		const timer = setTimeout(async () => {
			try {
				const next = await api.admin.orders.get(before.id);
				for (const refund of next.refunds) {
					const was = before.refunds.find((r) => r.id === refund.id);
					if (was?.status !== 'PENDING' || refund.status === 'PENDING') continue;
					if (refund.status === 'SUCCEEDED') toast.success('Refund succeeded', `${money(refund.amountCents)} is on its way back to the customer.`);
					else toast.error('Refund failed', `Stripe declined the ${money(refund.amountCents)} refund.`);
				}
				order = next;
			} finally {
				polls++;
			}
		}, POLL_MS);
		return () => clearTimeout(timer);
	});

	let refundOpen = $state(false);
	function onrefunded(refund: Refund) {
		if (!order) return;
		order = { ...order, refunds: [refund, ...order.refunds] };
		polls = 0;
		toast.info('Refund requested', 'It shows as pending until Stripe confirms it.');
	}

	let changing = $state<OrderStatus | null>(null);
	let cancelOpen = $state(false);
	let statusError = $state<string | null>(null);

	async function setStatus(to: OrderStatus) {
		if (!order) return;
		changing = to;
		statusError = null;
		try {
			order = await api.admin.orders.setStatus(order.id, to);
			cancelOpen = false;
			toast.success(`Order #${order.number} is now ${to.toLowerCase().replaceAll('_', ' ')}`);
		} catch (e) {
			statusError = errorMessage(e);
		} finally {
			changing = null;
		}
	}

	const itemColumns = [
		{ key: 'product', label: 'Product' },
		{ key: 'price', label: 'Unit price', align: 'end' as const },
		{ key: 'quantity', label: 'Qty', align: 'end' as const, width: '4rem' },
		{ key: 'total', label: 'Total', align: 'end' as const }
	];
	const refundColumns = [
		{ key: 'date', label: 'Requested' },
		{ key: 'reason', label: 'Reason' },
		{ key: 'status', label: 'Status' },
		{ key: 'amount', label: 'Amount', align: 'end' as const }
	];
</script>

{#if loadError}
	<PageHeader title="Order" back={{ href: '/orders', label: 'Orders' }} />
	<Alert tone="danger" title="Couldn’t load this order">
		{loadError}
		{#snippet actions()}<Button size="sm" variant="secondary" onclick={() => load(page.params.id!)}>Try again</Button>{/snippet}
	</Alert>
{:else if !order}
	<PageHeader title="Order" back={{ href: '/orders', label: 'Orders' }} />
	<Skeleton height="28rem" radius="xl" />
{:else}
	{@const o = order}
	<PageHeader title="Order #{o.number}" description="Placed {formatDateTime(o.createdAt)}" back={{ href: '/orders', label: 'Orders' }}>
		{#snippet meta()}<OrderStatusBadge status={o.status} />{/snippet}
		{#snippet actions()}
			{#each transitions[o.status] as t (t.to)}
				{#if t.danger}
					<Button variant="secondary" onclick={() => ((statusError = null), (cancelOpen = true))}>{t.label}</Button>
				{:else}
					<Button variant="secondary" loading={changing === t.to} onclick={() => setStatus(t.to)}>{t.label}</Button>
				{/if}
			{/each}
			{#if refundable > 0}
				<Button onclick={() => (refundOpen = true)}><Undo2 size={16} aria-hidden="true" />Issue refund</Button>
			{/if}
		{/snippet}
	</PageHeader>

	{#if statusError && !cancelOpen}
		<div class="notice"><Alert tone="danger" title="The status didn’t change" onclose={() => (statusError = null)}>{statusError}</Alert></div>
	{/if}

	<div class="layout">
		<div class="main">
			<Card title="Items" padding="none">
				<Table dense columns={itemColumns} rows={o.items} rowKey={(item: OrderItem) => item.productId ?? item.productName} caption="Items">
					{#snippet cell(item: OrderItem, column)}
						{#if column.key === 'product'}
							<div class="product">
								<ProductImage src={item.imageUrl} alt="" ratio="1" class="thumb" />
								{#if item.productId}<a href="/products/{item.productId}">{item.productName}</a>{:else}{item.productName}{/if}
							</div>
						{:else if column.key === 'price'}
							<span class="num">{money(item.unitPriceCents)}</span>
						{:else if column.key === 'quantity'}
							<span class="num">{item.quantity}</span>
						{:else}
							<span class="num">{money(item.unitPriceCents * item.quantity)}</span>
						{/if}
					{/snippet}
				</Table>
				<dl class="totals">
					<div><dt>Subtotal</dt><dd class="num">{money(o.subtotalCents)}</dd></div>
					<div class="strong"><dt>Total</dt><dd class="num">{money(o.totalCents)}</dd></div>
					{#if o.refundedCents > 0}
						<div><dt>Refunded</dt><dd class="num">−{money(o.refundedCents)}</dd></div>
						<div class="strong"><dt>Net</dt><dd class="num">{money(o.totalCents - o.refundedCents)}</dd></div>
					{/if}
				</dl>
			</Card>

			<Card title="Refunds" description={pending ? undefined : 'Refunds settle once Stripe confirms them.'} padding="none">
				{#snippet actions()}
					{#if pending}
						<span class="waiting" role="status">
							{#if polls < MAX_POLLS}<Spinner size={14} label="" />Waiting for Stripe to confirm…{:else}Still pending. Reload later to check.{/if}
						</span>
					{/if}
				{/snippet}
				{#if o.refunds.length}
					<Table dense columns={refundColumns} rows={o.refunds} caption="Refunds">
						{#snippet cell(refund: Refund, column)}
							{#if column.key === 'date'}
								<span class="muted nowrap">{formatDateTime(refund.createdAt)}</span>
							{:else if column.key === 'reason'}
								{refund.reason ?? '—'}
							{:else if column.key === 'status'}
								<Badge tone={refundStatuses[refund.status].tone} dot size="sm">{refundStatuses[refund.status].label}</Badge>
							{:else}
								<span class="num">{money(refund.amountCents)}</span>
							{/if}
						{/snippet}
					</Table>
				{:else}
					<p class="none muted">No refunds on this order.</p>
				{/if}
			</Card>
		</div>

		<div class="side">
			<Card title="Customer">
				<p class="strong-text">{o.customer.firstName} {o.customer.lastName}</p>
				<a class="link" href="mailto:{o.customer.email}">{o.customer.email}</a>
			</Card>
			<Card title="Shipping address">
				{#if o.shippingAddress}
					{@const a = o.shippingAddress}
					<address>
						{a.name}<br />{a.line1}<br />{#if a.line2}{a.line2}<br />{/if}
						{a.postalCode} {a.city}{a.state ? `, ${a.state}` : ''}<br />{a.country}
					</address>
				{:else}
					<p class="muted">Collected at checkout once the customer pays.</p>
				{/if}
			</Card>
			<Card title="Payment">
				<dl class="facts">
					<div><dt>Status</dt><dd>{o.paidAt ? 'Paid' : 'Not paid'}</dd></div>
					{#if o.paidAt}<div><dt>Paid</dt><dd>{formatDateTime(o.paidAt)}</dd></div>{/if}
					<div><dt>Total</dt><dd class="num">{money(o.totalCents)}</dd></div>
					<div><dt>Refunded</dt><dd class="num">{money(o.refundedCents)}</dd></div>
					<div><dt>Refundable</dt><dd class="num">{money(refundable)}</dd></div>
				</dl>
			</Card>
		</div>
	</div>

	<RefundDialog bind:open={refundOpen} order={o} {onrefunded} />
	<ConfirmDialog
		bind:open={cancelOpen}
		title="Cancel order #{o.number}?"
		description="The customer hasn’t paid yet. Cancelling closes the order for good."
		confirmLabel="Cancel order"
		danger
		busy={changing === 'CANCELLED'}
		error={statusError}
		onconfirm={() => setStatus('CANCELLED')}
	/>
{/if}

<style>
	.notice {
		margin-bottom: var(--space-4);
	}
	.layout {
		display: grid;
		gap: var(--space-4);
		align-items: start;
	}
	@media (min-width: 1100px) {
		.layout {
			grid-template-columns: minmax(0, 1fr) 20rem;
		}
	}
	.main,
	.side {
		display: grid;
		gap: var(--space-4);
		min-width: 0;
	}
	.product {
		display: flex;
		align-items: center;
		gap: var(--space-3);
	}
	.product :global(.thumb) {
		flex: none;
		width: 2.25rem;
		border-radius: var(--radius-sm);
	}
	.product a {
		color: var(--color-text);
		font-weight: var(--weight-medium);
		text-decoration: none;
	}
	.product a:hover {
		text-decoration: underline;
	}
	.totals {
		display: grid;
		gap: var(--space-1-5);
		margin: 0;
		padding: var(--space-4) var(--space-4) var(--space-5);
		border-top: 1px solid var(--color-border-subtle);
		font-size: var(--text-sm);
	}
	.totals div,
	.facts div {
		display: flex;
		justify-content: space-between;
		gap: var(--space-4);
	}
	.totals div {
		margin-left: auto;
		width: min(100%, 18rem);
	}
	.totals dt,
	.facts dt {
		color: var(--color-text-muted);
	}
	dd {
		margin: 0;
	}
	.totals .strong {
		font-weight: var(--weight-semibold);
	}
	.totals .strong dt {
		color: var(--color-text);
	}
	.facts {
		display: grid;
		gap: var(--space-2);
		margin: 0;
		font-size: var(--text-sm);
	}
	.waiting {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		color: var(--color-warning-text);
		font-size: var(--text-sm);
	}
	.none {
		padding: var(--space-5) var(--space-6);
		font-size: var(--text-sm);
	}
	.strong-text {
		font-weight: var(--weight-medium);
	}
	.link {
		color: var(--color-accent-text);
		font-size: var(--text-sm);
	}
	address {
		font-size: var(--text-sm);
		font-style: normal;
		line-height: var(--leading-normal);
	}
</style>
