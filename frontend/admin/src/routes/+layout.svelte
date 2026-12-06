<script lang="ts">
	import '@shop/ui/styles.css';
	import '../app.css';
	import { Spinner, Toaster } from '@shop/ui';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { redirectFor } from '#lib/access.ts';
	import { restoreSession, session } from '#lib/session.svelte.ts';

	let { children } = $props();

	restoreSession();

	// One guard for every route: nothing renders until the session is known and the path is allowed.
	const redirect = $derived(session.ready ? redirectFor(session.user, page.url) : null);
	$effect(() => {
		if (redirect) goto(redirect, { replace: true });
	});
</script>

{#if session.ready && !redirect}
	{@render children()}
{:else}
	<div class="boot"><Spinner size={24} label="Loading the admin" /></div>
{/if}
<Toaster />

<style>
	.boot {
		display: grid;
		place-items: center;
		min-height: 100dvh;
		color: var(--color-text-subtle);
	}
</style>
