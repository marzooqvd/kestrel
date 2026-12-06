<script lang="ts">
	import { Button, Field, Input } from '@shop/ui';
	import { goto } from '$app/navigation';
	import AuthShell from '#lib/components/AuthShell.svelte';
	import { api, formErrors, noErrors } from '#lib/api.ts';

	let { data } = $props();

	let busy = $state(false);
	let errors = $state.raw(noErrors);

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		const form = new FormData(event.currentTarget as HTMLFormElement);
		const text = (key: string) => String(form.get(key) ?? '').trim();
		busy = true;
		errors = noErrors;
		try {
			// Registering signs in, which merges the guest cart (see state.svelte.ts).
			await api.register({
				firstName: text('firstName'),
				lastName: text('lastName'),
				email: text('email'),
				password: String(form.get('password'))
			});
			await goto(data.next);
		} catch (error) {
			errors = formErrors(error);
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head>
	<title>Create an account · Kestrel</title>
</svelte:head>

<AuthShell title="Create an account" subtitle="Save your cart, check out faster and follow your orders." error={errors.message}>
	<form class="form" onsubmit={submit}>
		<div class="names">
			<Field label="First name" error={errors.fields.firstName}>
				<Input name="firstName" autocomplete="given-name" required />
			</Field>
			<Field label="Last name" error={errors.fields.lastName}>
				<Input name="lastName" autocomplete="family-name" required />
			</Field>
		</div>
		<Field label="Email" error={errors.fields.email}>
			<Input type="email" name="email" autocomplete="email" required />
		</Field>
		<Field label="Password" hint="At least 8 characters." error={errors.fields.password}>
			<Input type="password" name="password" autocomplete="new-password" minlength={8} required />
		</Field>
		<Button type="submit" size="lg" full loading={busy}>Create account</Button>
	</form>
	{#snippet footer()}
		Already have an account? <a href="/login?redirect={encodeURIComponent(data.next)}">Sign in</a>
	{/snippet}
</AuthShell>

<style>
	.form {
		display: flex;
		flex-direction: column;
		gap: var(--space-5);
	}
	.names {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(10rem, 1fr));
		gap: var(--space-5) var(--space-4);
	}
</style>
