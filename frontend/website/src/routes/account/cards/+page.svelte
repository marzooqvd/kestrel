<script lang="ts">
	import CreditCard from '@lucide/svelte/icons/credit-card';
	import Plus from '@lucide/svelte/icons/plus';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import type { Card as SavedCard } from '@shop/api';
	import { Button, Card, EmptyState, IconButton, Modal, toast } from '@shop/ui';
	import { onMount } from 'svelte';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import AddCardModal from '#lib/components/AddCardModal.svelte';
	import { api, errorMessage } from '#lib/api.ts';

	let { data } = $props();

	let cards = $derived(data.cards);
	let adding = $state(false);
	let removing = $state<SavedCard | null>(null);
	let deleting = $state(false);

	const brand = (card: SavedCard) => card.brand.charAt(0).toUpperCase() + card.brand.slice(1);
	const describe = (card: SavedCard) => `${brand(card)} ending in ${card.last4}`;

	async function reload() {
		cards = await api.me.cards();
	}

	// A payment method that had to leave the page comes back here with Stripe's redirect_status.
	onMount(() => {
		if (page.url.searchParams.get('redirect_status') !== 'succeeded') return;
		toast.success('Card saved');
		goto('/account/cards', { replace: true });
	});

	async function remove() {
		if (!removing) return;
		deleting = true;
		try {
			await api.me.deleteCard(removing.id);
			toast.success('Card removed', describe(removing));
			removing = null;
			await reload();
		} catch (error) {
			toast.error('Could not remove the card', errorMessage(error));
		} finally {
			deleting = false;
		}
	}
</script>

<svelte:head>
	<title>Saved cards · Kestrel</title>
</svelte:head>

<Card title="Saved cards" description="Cards you save are offered at checkout." padding="lg">
	{#snippet actions()}
		<Button size="sm" onclick={() => (adding = true)}><Plus size={15} aria-hidden="true" /> Add card</Button>
	{/snippet}
	{#if cards.length}
		<ul role="list" class="cards">
			{#each cards as card (card.id)}
				<li class="card">
					<span class="icon"><CreditCard size={20} aria-hidden="true" /></span>
					<span class="details">
						<span class="name">{brand(card)} •••• {card.last4}</span>
						<span class="muted">Expires {String(card.expMonth).padStart(2, '0')}/{card.expYear}</span>
					</span>
					<IconButton icon={Trash2} label="Remove {describe(card)}" onclick={() => (removing = card)} />
				</li>
			{/each}
		</ul>
	{:else}
		<EmptyState icon={CreditCard} title="No saved cards" description="Add one now so checkout is a click away." />
	{/if}
</Card>

<AddCardModal bind:open={adding} onadded={reload} />

<Modal
	open={removing !== null}
	onclose={() => (removing = null)}
	title="Remove this card?"
	description={removing ? `${describe(removing)} won’t be offered at checkout any more.` : undefined}
	size="sm"
>
	{#snippet footer()}
		<Button variant="ghost" onclick={() => (removing = null)}>Keep it</Button>
		<Button variant="danger" loading={deleting} onclick={remove}>Remove card</Button>
	{/snippet}
</Modal>

<style>
	.cards {
		display: flex;
		flex-direction: column;
	}
	.card {
		display: flex;
		align-items: center;
		gap: var(--space-4);
		padding-block: var(--space-3);
	}
	.card + .card {
		border-top: 1px solid var(--color-border-subtle);
	}
	.icon {
		display: grid;
		place-items: center;
		width: 2.75rem;
		height: 2rem;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-sm);
		color: var(--color-text-muted);
	}
	.details {
		display: flex;
		flex: 1;
		flex-direction: column;
		min-width: 0;
	}
	.name {
		font-weight: var(--weight-medium);
	}
	.muted {
		font-size: var(--text-xs);
	}
</style>
