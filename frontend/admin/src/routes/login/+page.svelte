<script lang="ts">
	import { ApiError } from '@shop/api';
	import { Alert, Button, Card, Field, Input } from '@shop/ui';
	import BrandMark from '#lib/components/BrandMark.svelte';
	import { signIn } from '#lib/session.svelte.ts';

	let email = $state('');
	let password = $state('');
	let busy = $state(false);
	let error = $state<{ tone: 'warning' | 'danger'; title: string; detail: string } | null>(null);

	async function submit(event: SubmitEvent) {
		event.preventDefault();
		busy = true;
		error = null;
		try {
			// On success the root layout's guard moves on to the requested page.
			if ((await signIn(email, password)) === 'forbidden') {
				password = '';
				error = {
					tone: 'warning',
					title: 'This account has no admin access',
					detail: 'Only admins and managers can use the admin. You have been signed out.'
				};
			}
		} catch (e) {
			error =
				e instanceof ApiError
					? { tone: 'danger', title: 'Sign-in failed', detail: e.status === 401 ? 'The email or password is incorrect.' : e.message }
					: { tone: 'danger', title: 'Can’t reach the server', detail: 'Check that the API is running, then try again.' };
		} finally {
			busy = false;
		}
	}
</script>

<svelte:head><title>Sign in · Kestrel Admin</title></svelte:head>

<main class="login">
	<div class="column">
		<div class="brand"><BrandMark /></div>
		<Card padding="lg">
			<form onsubmit={submit}>
				<div class="intro">
					<h1>Sign in</h1>
					<p class="muted">Use your staff account to manage the store.</p>
				</div>
				{#if error}
					<Alert tone={error.tone} title={error.title}>
						{error.detail}
					</Alert>
				{/if}
				<Field label="Email">
					<Input type="email" autocomplete="username" required bind:value={email} />
				</Field>
				<Field label="Password">
					<Input type="password" autocomplete="current-password" required bind:value={password} />
				</Field>
				<Button type="submit" size="lg" full loading={busy}>Sign in</Button>
			</form>
		</Card>
	</div>
</main>

<style>
	.login {
		display: grid;
		place-items: center;
		min-height: 100dvh;
		padding: var(--space-6);
		background:
			radial-gradient(ellipse 80% 55% at 50% 0%, var(--color-accent-subtle), transparent),
			var(--color-bg);
	}
	.column {
		display: grid;
		gap: var(--space-6);
		width: min(100%, 25rem);
	}
	.brand {
		justify-self: center;
	}
	form {
		display: grid;
		gap: var(--space-5);
	}
	.intro {
		display: grid;
		gap: var(--space-1);
	}
	h1 {
		font-size: var(--text-2xl);
	}
	.intro p {
		font-size: var(--text-sm);
	}
</style>
