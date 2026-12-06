<script lang="ts">
	import { ApiError, type AdminProduct, type Layout } from '@shop/api';
	import { Alert, Badge, Button, Select, Skeleton, toast } from '@shop/ui';
	import { api } from '#lib/api.ts';
	import { snapshot, validateLayout } from '#lib/layout-editor.ts';
	import { relatedFor } from '#lib/preview.ts';
	import { errorMessage, resource } from '#lib/resource.svelte.ts';
	import { confirmLeavingWhen } from '#lib/unsaved.ts';
	import LayoutEditor from '#lib/components/LayoutEditor.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';

	let draft = $state<Layout>();
	let saved = $state('');
	let products = $state<AdminProduct[]>([]);
	let productId = $state('');
	let loadError = $state<string | null>(null);
	let saving = $state(false);
	let serverErrors = $state<string[]>([]);

	const product = $derived(products.find((p) => p.id === productId) ?? null);
	const related = resource(() => (product ? relatedFor(product) : Promise.resolve([])));
	const dirty = $derived(draft !== undefined && snapshot(draft) !== saved);
	const invalid = $derived(draft !== undefined && validateLayout(draft).length > 0);
	confirmLeavingWhen(() => dirty);

	async function load() {
		loadError = null;
		try {
			const [layout, page] = await Promise.all([
				api.admin.productLayout.get(),
				api.admin.products.list({ active: true, size: 50, sort: 'name_asc' })
			]);
			draft = layout;
			saved = snapshot(layout);
			products = page.content;
			productId = products.find((p) => p.layoutOverride === null)?.id ?? products[0]?.id ?? '';
		} catch (e) {
			loadError = errorMessage(e);
		}
	}
	load();

	async function save() {
		if (!draft) return;
		serverErrors = [];
		saving = true;
		try {
			draft = await api.admin.productLayout.update(draft);
			saved = snapshot(draft);
			toast.success('Layout saved', 'Every product without its own layout now uses it.');
		} catch (e) {
			serverErrors = e instanceof ApiError ? [e.message, ...(e.problem.errors ?? []).map((f) => `${f.field}: ${f.message}`)] : [errorMessage(e)];
		} finally {
			saving = false;
		}
	}
</script>

<PageHeader title="Product page layout" description="The default layout of every product page. A product can replace it with its own.">
	{#snippet meta()}
		{#if dirty}<Badge tone="warning" dot size="sm">Unsaved changes</Badge>{/if}
	{/snippet}
	{#snippet actions()}
		<Button variant="secondary" disabled={!dirty || saving} onclick={() => (draft = JSON.parse(saved))}>Discard</Button>
		<Button loading={saving} disabled={!dirty || invalid} onclick={save}>Save layout</Button>
	{/snippet}
</PageHeader>

{#if loadError}
	<Alert tone="danger" title="Couldn’t load the layout">
		{loadError}
		{#snippet actions()}<Button size="sm" variant="secondary" onclick={load}>Try again</Button>{/snippet}
	</Alert>
{:else if !draft}
	<div class="loading"><Skeleton height="32rem" radius="xl" /><Skeleton height="32rem" radius="xl" /></div>
{:else}
	<LayoutEditor bind:layout={draft} {product} related={related.data ?? []} {serverErrors}>
		{#snippet previewTools()}
			{#if products.length}
				<Select
					size="sm"
					aria-label="Preview with product"
					bind:value={productId}
					options={products.map((p) => ({ value: p.id, label: p.layoutOverride ? `${p.name} (own layout)` : p.name }))}
				/>
			{/if}
		{/snippet}
	</LayoutEditor>
{/if}

<style>
	.loading {
		display: grid;
		grid-template-columns: 25rem 1fr;
		gap: var(--space-4);
	}
</style>
