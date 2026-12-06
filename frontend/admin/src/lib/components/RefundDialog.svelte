<script lang="ts">
	import type { OrderDetail } from '@shop/api';
	import { Alert, Button, Checkbox, Field, Input, Modal, Textarea, formatMoney } from '@shop/ui';
	import { api } from '#lib/api.ts';
	import { currencySymbol } from '#lib/format.ts';
	import { amountText, parseAmount } from '#lib/money.ts';
	import { errorMessage } from '#lib/resource.svelte.ts';

	type Props = { open: boolean; order: OrderDetail; onrefunded: () => void };
	let { open = $bindable(), order, onrefunded }: Props = $props();

	const refundable = $derived(order.refundableCents);
	let amount = $state('');
	let reason = $state('');
	let restock = $state(true);
	let error = $state<string | null>(null);
	let busy = $state(false);

	$effect(() => {
		if (!open) return;
		amount = amountText(order.refundableCents, order.currency);
		reason = '';
		restock = true;
		error = null;
	});

	const cents = $derived(parseAmount(amount, order.currency));
	const amountError = $derived(
		cents === null ? 'Enter an amount such as 25 or 25.50.' : cents <= 0 ? 'Enter more than zero.' : cents > refundable ? `At most ${formatMoney(refundable, order.currency)} can be refunded.` : null
	);
	const money = (c: number) => formatMoney(c, order.currency);

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		if (amountError || cents === null) return;
		busy = true;
		error = null;
		try {
			await api.admin.orders.refund(order.id, { amountCents: cents, reason: reason.trim() || null, restock: restock && !order.restocked });
			open = false;
			onrefunded();
		} catch (e) {
			error = errorMessage(e);
		} finally {
			busy = false;
		}
	}
</script>

<Modal bind:open title="Issue refund" description="Order #{order.number} · {order.customer.email}" dismissible={false}>
	<form id="refund-form" class="form" onsubmit={submit}>
		{#if error}<Alert tone="danger" title="The refund wasn’t issued">{error}</Alert>{/if}

		<dl class="summary">
			<div><dt>Order total</dt><dd class="num">{money(order.totalCents)}</dd></div>
			<div><dt>Already refunded or pending</dt><dd class="num">{money(order.totalCents - refundable)}</dd></div>
			<div class="strong"><dt>Refundable</dt><dd class="num">{money(refundable)}</dd></div>
		</dl>

		<Field label="Amount" error={amount ? amountError : null} hint="Defaults to the full refundable amount. Lower it for a partial refund.">
			<Input bind:value={amount} inputmode="decimal">
				{#snippet leading()}{currencySymbol(order.currency)}{/snippet}
				{#snippet trailing()}
					<Button variant="ghost" size="sm" onclick={() => (amount = amountText(refundable, order.currency))} disabled={cents === refundable}>Full</Button>
				{/snippet}
			</Input>
		</Field>
		<Field label="Reason" hint="Optional. Kept with the order’s refund history.">
			<Textarea bind:value={reason} rows={2} placeholder="Item arrived damaged" />
		</Field>
		{#if order.restocked}
			<p class="note">Items already returned to stock.</p>
		{:else}
			<Checkbox bind:checked={restock} description="Adds this order's items back to inventory once Stripe confirms the refund.">Return items to stock</Checkbox>
		{/if}
		<p class="remaining">
			Remaining refundable after this refund:
			<strong class="num">{money(Math.max(0, refundable - (amountError ? 0 : (cents ?? 0))))}</strong>
		</p>
	</form>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (open = false)}>Cancel</Button>
		<Button type="submit" form="refund-form" variant="danger" loading={busy} disabled={!!amountError}>
			Refund {amountError ? '' : money(cents ?? 0)}
		</Button>
	{/snippet}
</Modal>

<style>
	.form {
		display: grid;
		gap: var(--space-5);
	}
	.summary {
		display: grid;
		gap: var(--space-1-5);
		padding: var(--space-3) var(--space-4);
		border-radius: var(--radius-lg);
		background: var(--color-surface-muted);
		font-size: var(--text-sm);
	}
	.summary div {
		display: flex;
		justify-content: space-between;
		gap: var(--space-4);
	}
	.summary dt {
		color: var(--color-text-muted);
	}
	.summary dd {
		margin: 0;
	}
	.summary .strong {
		padding-top: var(--space-1-5);
		border-top: 1px solid var(--color-border);
		font-weight: var(--weight-semibold);
	}
	.summary .strong dt {
		color: var(--color-text);
	}
	.remaining,
	.note {
		color: var(--color-text-muted);
		font-size: var(--text-sm);
	}
	.remaining strong {
		color: var(--color-text);
	}
</style>
