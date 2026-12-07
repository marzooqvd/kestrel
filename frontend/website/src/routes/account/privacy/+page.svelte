<script lang="ts">
	import Download from '@lucide/svelte/icons/download';
	import type { DataRequest } from '@shop/api';
	import { Alert, Badge, Button, Card, Modal, toast } from '@shop/ui';
	import { goto } from '$app/navigation';
	import { api, errorMessage } from '#lib/api.ts';
	import { formatDate } from '#lib/orders.ts';
	import { awaitDeletion, pollUntil } from '#lib/poll.ts';

	let { data } = $props();

	const DOWNLOAD_HOURS = 24;
	const inProgress = (r: DataRequest) => r.status === 'PENDING' || r.status === 'PROCESSING';
	const expired = (r: DataRequest) =>
		!!r.completedAt && Date.now() - Date.parse(r.completedAt) > DOWNLOAD_HOURS * 3600_000;

	let requests = $derived(data.requests);
	const exports = $derived(requests.filter((r) => r.type === 'EXPORT'));
	const exporting = $derived(exports.some(inProgress));
	const latestDeletion = $derived(requests.find((r) => r.type === 'DELETE'));
	const deletingId = $derived(latestDeletion && inProgress(latestDeletion) ? latestDeletion.id : null);
	let requesting = $state(false);
	let confirmOpen = $state(false);
	let requestingDeletion = $state(false);

	$effect(() => {
		if (!exporting) return;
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

	$effect(() => {
		if (!deletingId) return;
		const controller = new AbortController();
		awaitDeletion(() => api.me.dataRequests().then((list) => (requests = list)), deletingId, {
			intervalMs: 2000,
			maxAttempts: 150,
			signal: controller.signal
		})
			.then((status) => {
				if (status === 'COMPLETED') return accountDeleted();
			})
			.catch((error) => toast.error('Could not check on your account deletion', errorMessage(error)));
		return () => controller.abort();
	});

	async function accountDeleted() {
		await api.logout().catch(() => {});
		toast({
			tone: 'success',
			title: 'Your account has been deleted',
			description: 'You’ve been signed out. Thanks for shopping with us.',
			duration: 10_000
		});
		await goto('/');
	}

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
		requestingDeletion = true;
		try {
			requests = [await api.me.createDataRequest('DELETE'), ...requests];
			confirmOpen = false;
		} catch (error) {
			toast.error('Could not request deletion', errorMessage(error));
		} finally {
			requestingDeletion = false;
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
		<Button size="sm" variant="secondary" loading={requesting} disabled={exporting} onclick={requestExport}>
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
		{#if deletingId}
			<Alert title="Deleting your account…">We’ll sign you out as soon as it’s done.</Alert>
		{:else}
			{#if latestDeletion?.status === 'FAILED'}
				<Alert tone="danger" title="Your account wasn’t deleted">
					Something went wrong on our side. You’re still signed in, and you can try again.
				</Alert>
			{/if}
			<div><Button variant="danger" onclick={() => (confirmOpen = true)}>Delete my account</Button></div>
		{/if}
	</div>
</Card>

<Modal bind:open={confirmOpen} title="Delete your account?" description="This can’t be undone." size="sm">
	<p class="confirm">We’ll sign you out as soon as it’s done, and you won’t be able to sign in to this account again.</p>
	{#snippet footer()}
		<Button variant="ghost" onclick={() => (confirmOpen = false)}>Keep my account</Button>
		<Button variant="danger" loading={requestingDeletion} onclick={deleteAccount}>Delete account</Button>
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
