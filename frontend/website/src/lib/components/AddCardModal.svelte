<script lang="ts">
	import type { Stripe, StripeElements } from '@stripe/stripe-js';
	import { Alert, Button, Modal, Spinner, toast } from '@shop/ui';
	import { api, errorMessage } from '#lib/api.ts';
	import { session } from '#lib/state.svelte.ts';

	let { open = $bindable(false), onadded }: { open?: boolean; onadded: () => unknown } = $props();

	let mountPoint: HTMLDivElement;
	let addressPoint: HTMLDivElement;
	let phase = $state<'loading' | 'ready' | 'saving'>('loading');
	let error = $state('');
	let stripe: Stripe | null = null;
	let elements: StripeElements | null = null;

	function appearance() {
		const css = getComputedStyle(document.documentElement);
		const token = (name: string) => css.getPropertyValue(name).trim();
		return {
			theme: 'stripe' as const,
			variables: {
				colorPrimary: token('--color-accent'),
				colorText: token('--color-text'),
				colorDanger: token('--color-danger'),
				borderRadius: token('--radius-md'),
				fontFamily: token('--font-sans')
			}
		};
	}

	$effect(() => {
		if (!open) return;
		let cancelled = false;
		phase = 'loading';
		error = '';
		(async () => {
			try {
				const [{ clientSecret, publishableKey }, { loadStripe }] = await Promise.all([
					api.me.createSetupIntent(),
					import('@stripe/stripe-js')
				]);
				const instance = await loadStripe(publishableKey);
				if (!instance) throw new Error('Stripe.js failed to load');
				if (cancelled) return;
				stripe = instance;
				elements = instance.elements({ clientSecret, appearance: appearance() });
				const user = session.user;
				elements
					.create('address', { mode: 'billing', defaultValues: { name: user ? `${user.firstName} ${user.lastName}` : '' } })
					.mount(addressPoint);
				const payment = elements.create('payment', { fields: { billingDetails: { email: 'never' } } });
				payment.on('ready', () => (phase = 'ready'));
				payment.mount(mountPoint);
			} catch (e) {
				if (!cancelled) error = errorMessage(e);
			}
		})();
		return () => {
			cancelled = true;
			elements?.getElement('payment')?.destroy();
			elements?.getElement('address')?.destroy();
			stripe = elements = null;
		};
	});

	async function save() {
		if (!stripe || !elements) return;
		phase = 'saving';
		error = '';
		const { error: stripeError } = await stripe.confirmSetup({
			elements,
			redirect: 'if_required',
			confirmParams: {
				return_url: `${location.origin}/account/cards`,
				payment_method_data: { allow_redisplay: 'always', billing_details: { email: session.user?.email ?? '' } }
			}
		});
		if (stripeError) {
			error = stripeError.message ?? 'Your card couldn’t be saved.';
			phase = 'ready';
			return;
		}
		open = false;
		toast.success('Card saved');
		onadded();
	}
</script>

<Modal bind:open title="Add a card" description="Saved cards are offered at checkout." dismissible={false}>
	{#if error}<div class="error"><Alert tone="danger">{error}</Alert></div>{/if}
	{#if phase === 'loading' && !error}
		<p class="loading"><Spinner size={18} label="Loading" /> Loading the secure card form…</p>
	{/if}
	<div class="fields">
		<div bind:this={addressPoint}></div>
		<div bind:this={mountPoint}></div>
	</div>
	{#snippet footer()}
		<Button variant="ghost" onclick={() => (open = false)}>Cancel</Button>
		<Button loading={phase === 'saving'} disabled={phase === 'loading'} onclick={save}>Save card</Button>
	{/snippet}
</Modal>

<style>
	.error {
		margin-bottom: var(--space-4);
	}
	.fields {
		display: grid;
		gap: var(--space-4);
	}
	.loading {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		padding-block: var(--space-6);
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
</style>
