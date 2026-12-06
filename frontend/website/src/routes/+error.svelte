<script lang="ts">
	import SearchX from '@lucide/svelte/icons/search-x';
	import { Button, EmptyState } from '@shop/ui';
	import { page } from '$app/state';

	const notFound = $derived(page.status === 404);
</script>

<svelte:head>
	<title>{notFound ? 'Not found' : 'Something went wrong'} · Kestrel</title>
</svelte:head>

<div class="k-container page">
	<EmptyState
		icon={SearchX}
		title={notFound ? 'We couldn’t find that page' : 'Something went wrong'}
		description={page.error?.message ?? 'Please try again in a moment.'}
	>
		{#snippet actions()}
			<Button href="/">Go to the home page</Button>
			<Button variant="secondary" href="/shop">Shop all products</Button>
		{/snippet}
	</EmptyState>
</div>
