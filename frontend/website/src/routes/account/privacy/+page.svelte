<script lang="ts">
	import Download from '@lucide/svelte/icons/download';
	import type { DataRequest } from '@shop/api';
	import { Alert, Badge, Button, Card, Modal, toast } from '@shop/ui';
	import { api, errorMessage } from '#lib/api.ts';
	import { formatDate } from '#lib/orders.ts';
	import { pollUntil } from '#lib/poll.ts';
	import { logout } from '#lib/state.svelte.ts';

	let { data } = $props();

	const DOWNLOAD_HOURS = 24;
	const inProgress = (r: DataRequest) => r.status === 'PENDING' || r.status === 'PROCESSING';
	const expired = (r: DataRequest) =>
		!!r.completedAt && Date.now() - Date.parse(r.completedAt) > DOWNLOAD_HOURS * 3600_000;

	let requests = $derived(data.requests);
	const exports = $derived(requests.filter((r) => r.type === 'EXPORT'));
	const pending = $derived(requests.some(inProgress));
	const deletionPending = $derived(requests.some((r) => r.type === 'DELETE' && inProgress(r)));
	let requesting = $state(false);
	let confirmOpen = $state(false);
	let deleting = $state(false);

	// While a request is processing, check every few seconds; stops once nothing is pending or the page closes.
	$effect(() => {
		if (!pending) return;
		const controller = new AbortController();
		pollUntil(() => api.me.dataRequests(), (list) => !list.some(inProgress), {
			intervalMs: 3000,
			maxAttempts: 100,
			signal: controller.signal
		})
			.then((list) => {
				if (!controller.signal.aborted) requests = list;
			})
			.catch(() => {});
		return () => controller.abort();
	});

	async function requestExport() {
		requesting = true;
		try {
			requests = [await api.me.createDataRequest('EXPORT'), ...requests];
			toast.success('Export requested', 'Your file will be ready to download here shortly.');
		} catch (error) {
			toast.error('Could not request an export', errorMessage(error));
		} finally {
			requesting = false;
		}
	}

	async function deleteAccount() {
		deleting = true;
		try {
			await api.me.createDataRequest('DELETE');
			confirmOpen = false;
			toast.success('Your account is being deleted', 'You’ve been signed out.');
			await logout();
		} catch (error) {
			toast.error('Could not request deletion', errorMessage(error));
			deleting = false;
		}
	}
</script>

<svelte:head>
	<title>Privacy · Kestrel</title>
</svelte:head>

<Card
	title="Download your data"
	description="A JSON file with your profile, orders, wishlist and cart. Each link works for {DOWNLOAD_HOURS} hours."
	padding="lg"
>
	{#snippet actions()}
		<Button size="sm" variant="secondary" loading={requesting} disabled={exports.some(inProgress)} onclick={requestExport}>
			Request export
		</Button>
	{/snippet}
	{#if exports.length}
		<ul role="list" class="requests">
			{#each exports as request (request.id)}
				<li>
					<span class="when">
						Requested {formatDate(request.createdAt)}
						{#if request.completedAt}<span class="muted">Ready {formatDate(request.completedAt)}</span>{/if}
					</span>
					{#if inProgress(request)}
						<Badge tone="info" dot>Preparing</Badge>
					{:else if request.status === 'FAILED'}
						<Badge tone="danger">Failed</Badge>
					{:else if expired(request) || !request.downloadUrl}
						<Badge>Expired</Badge>
					{:else}
						<Button size="sm" href={request.downloadUrl} download="kestrel-data.json">
							<Download size={15} aria-hidden="true" /> Download
						</Button>
					{/if}
				</li>
			{/each}
		</ul>
	{:else}
		<p class="muted">You haven’t requested an export yet.</p>
	{/if}
</Card>

<Card title="Delete your account" padding="lg">
	<div class="delete">
		<p>
			We’ll remove your name, email and photo, detach your saved cards and sign you out everywhere. Your orders stay on
			record without your details, because we must keep them for accounting.
		</p>
		{#if deletionPending}
			<Alert tone="warning">Your account deletion is in progress.</Alert>
		{:else}
			<div><Button variant="danger" onclick={() => (confirmOpen = true)}>Delete my account</Button></div>
		{/if}
	</div>
</Card>

<Modal bind:open={confirmOpen} title="Delete your account?" description="This can’t be undone." size="sm">
	<p class="confirm">You’ll be signed out straight away, and you won’t be able to sign in to this account again.</p>
	{#snippet footer()}
		<Button variant="ghost" onclick={() => (confirmOpen = false)}>Keep my account</Button>
		<Button variant="danger" loading={deleting} onclick={deleteAccount}>Delete account</Button>
	{/snippet}
</Modal>

<style>
	.requests {
		display: flex;
		flex-direction: column;
	}
	.requests li {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-3);
		padding-block: var(--space-3);
	}
	.requests li + li {
		border-top: 1px solid var(--color-border-subtle);
	}
	.when {
		display: flex;
		flex-direction: column;
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.when .muted {
		font-size: var(--text-xs);
		font-weight: var(--weight-regular);
	}
	p.muted {
		font-size: var(--text-sm);
	}
	.delete {
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		gap: var(--space-4);
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.confirm {
		font-size: var(--text-sm);
	}
</style>
