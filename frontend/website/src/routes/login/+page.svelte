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
		busy = true;
		errors = noErrors;
		try {
			// Signing in merges the guest cart (see state.svelte.ts).
			await api.login({ email: String(form.get('email')).trim(), password: String(form.get('password')) });
			await goto(data.next);
		} catch (error) {
			errors = formErrors(error);
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head>
	<title>Sign in · Kestrel</title>
</svelte:head>

<AuthShell title="Welcome back" subtitle="Sign in to check out, track orders and keep a wishlist." error={errors.message}>
	<form class="form" onsubmit={submit}>
		<Field label="Email" error={errors.fields.email}>
			<Input type="email" name="email" autocomplete="email" required />
		</Field>
		<Field label="Password" error={errors.fields.password}>
			<Input type="password" name="password" autocomplete="current-password" required />
		</Field>
		<Button type="submit" size="lg" full loading={busy}>Sign in</Button>
	</form>
	{#snippet footer()}
		New to Kestrel? <a href="/register?redirect={encodeURIComponent(data.next)}">Create an account</a>
	{/snippet}
</AuthShell>

<style>
	.form {
		display: flex;
		flex-direction: column;
		gap: var(--space-5);
	}
</style>
