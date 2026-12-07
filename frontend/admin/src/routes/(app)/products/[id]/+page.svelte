<script lang="ts">
	import { ApiError, STORE_CURRENCY, type AdminProduct, type Category, type Layout, type ProductDetail } from '@shop/api';
	import { Alert, Badge, Button, Skeleton, Tabs, toast } from '@shop/ui';
	import LayoutTemplate from '@lucide/svelte/icons/layout-template';
	import RotateCcw from '@lucide/svelte/icons/rotate-ccw';
	import Trash2 from '@lucide/svelte/icons/trash-2';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api.ts';
	import { snapshot, validateLayout } from '#lib/layout-editor.ts';
	import { parseAmount } from '#lib/money.ts';
	import { draftFrom, toUpdate, type ProductDraft } from '#lib/product-form.ts';
	import { relatedFor } from '#lib/preview.ts';
	import { errorMessage, resource } from '#lib/resource.svelte.ts';
	import { confirmLeavingWhen } from '#lib/unsaved.ts';
	import ConfirmDialog from '#lib/components/ConfirmDialog.svelte';
	import LayoutEditor from '#lib/components/LayoutEditor.svelte';
	import LayoutPreview from '#lib/components/LayoutPreview.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import ProductDetailsForm from '#lib/components/ProductDetailsForm.svelte';

	let product = $state<AdminProduct>();
	let draft = $state<ProductDraft>();
	let saved = $state('');
	let categories = $state<Category[]>([]);
	let globalLayout = $state<Layout>({ blocks: [] });
	let loadError = $state<string | null>(null);
	let tab = $state('details');

	let saving = $state(false);
	let errors = $state<Record<string, string>>({});
	let formError = $state<string | null>(null);
	let stockChanged = $state(false);
	let reloadingStock = $state(false);
	let layoutErrors = $state<string[]>([]);

	let deleted = false;
	const dirty = $derived(draft !== undefined && snapshot(draft) !== saved);
	confirmLeavingWhen(() => dirty && !deleted);

	const preview = $derived.by((): ProductDetail | null => {
		if (!product || !draft) return null;
		return {
			...product,
			name: draft.name || product.name,
			description: draft.description,
			priceCents: parseAmount(draft.price, STORE_CURRENCY) ?? product.priceCents,
			images: draft.images,
			imageUrl: draft.images[0] ?? null,
			attributes: Object.fromEntries(draft.attributes.filter((a) => a.key.trim()).map((a) => [a.key, a.value]))
		};
	});
	const related = resource(() => (product ? relatedFor(product) : Promise.resolve([])));

	async function load(id: string) {
		loadError = null;
		try {
			const [p, tree, layout] = await Promise.all([
				api.admin.products.get(id),
				api.admin.categories.list(),
				api.admin.productLayout.get()
			]);
			setProduct(p);
			categories = tree;
			globalLayout = layout;
		} catch (e) {
			loadError = errorMessage(e);
		}
	}

	function setProduct(p: AdminProduct) {
		product = p;
		draft = draftFrom(p);
		saved = snapshot(draft);
	}

	$effect(() => {
		load(page.params.id!);
	});

	async function save() {
		if (!draft || !product) return;
		formError = null;
		stockChanged = false;
		layoutErrors = [];
		const result = toUpdate(draft, product);
		if ('errors' in result) {
			errors = result.errors;
			tab = 'details';
			return;
		}
		if (draft.layoutOverride && validateLayout(draft.layoutOverride).length) {
			tab = 'layout';
			return;
		}
		errors = {};
		saving = true;
		try {
			setProduct(await api.admin.products.update(product.id, result.input));
			toast.success('Product saved', product.name);
		} catch (e) {
			if (!(e instanceof ApiError)) formError = errorMessage(e);
			else if (e.problem.code === 4008) {
				stockChanged = true;
				tab = 'details';
			} else if (e.problem.code === 4005) {
				layoutErrors = [e.message, ...(e.problem.errors ?? []).map((f) => f.message)];
				tab = 'layout';
			} else {
				errors = e.fieldErrors;
				formError = e.message;
				if (Object.keys(errors).length) tab = 'details';
			}
		} finally {
			saving = false;
		}
	}

	async function reloadStock() {
		if (!draft || !product) return;
		reloadingStock = true;
		try {
			const { stock } = await api.admin.products.get(product.id);
			product.stock = stock;
			draft.stock = String(stock);
			saved = snapshot({ ...JSON.parse(saved), stock: draft.stock });
			stockChanged = false;
		} catch (e) {
			formError = errorMessage(e);
		} finally {
			reloadingStock = false;
		}
	}

	let resetOpen = $state(false);
	let deleteOpen = $state(false);
	let deleteBusy = $state(false);
	let deleteError = $state<string | null>(null);

	async function remove() {
		if (!product) return;
		deleteBusy = true;
		try {
			await api.admin.products.delete(product.id);
			deleted = true;
			toast.success('Product deleted', product.name);
			await goto('/products');
		} catch (e) {
			deleteError = errorMessage(e);
		} finally {
			deleteBusy = false;
		}
	}
</script>

{#if loadError}
	<PageHeader title="Product" back={{ href: '/products', label: 'Products' }} />
	<Alert tone="danger" title="Couldn’t load this product">
		{loadError}
		{#snippet actions()}<Button size="sm" variant="secondary" onclick={() => load(page.params.id!)}>Try again</Button>{/snippet}
	</Alert>
{:else if !product || !draft}
	<PageHeader title="Product" back={{ href: '/products', label: 'Products' }} />
	<Skeleton height="30rem" radius="xl" />
{:else}
	<PageHeader title={product.name} back={{ href: '/products', label: 'Products' }}>
		{#snippet meta()}
			<Badge tone={product!.active ? 'success' : 'neutral'} dot size="sm">{product!.active ? 'Active' : 'Inactive'}</Badge>
			{#if dirty}<Badge tone="warning" dot size="sm">Unsaved changes</Badge>{/if}
		{/snippet}
		{#snippet actions()}
			<Button variant="secondary" onclick={() => ((deleteError = null), (deleteOpen = true))}>
				<Trash2 size={16} aria-hidden="true" />Delete
			</Button>
			<Button variant="secondary" disabled={!dirty || saving} onclick={() => (draft = JSON.parse(saved))}>Discard</Button>
			<Button loading={saving} disabled={!dirty} onclick={save}>Save product</Button>
		{/snippet}
	</PageHeader>

	{#if formError}
		<div class="form-error"><Alert tone="danger" title="The product wasn’t saved" onclose={() => (formError = null)}>{formError}</Alert></div>
	{/if}
	{#if stockChanged}
		<div class="form-error">
			<Alert tone="warning" title="Stock changed since you opened this product" onclose={() => (stockChanged = false)}>
				Stock went down in the meantime, so your change would take it below zero. Nothing was saved.
				{#snippet actions()}
					<Button size="sm" variant="secondary" loading={reloadingStock} onclick={reloadStock}>Load current stock</Button>
				{/snippet}
			</Alert>
		</div>
	{/if}

	<Tabs
		label="Product sections"
		bind:value={tab}
		items={[
			{ value: 'details', label: 'Details' },
			{ value: 'layout', label: draft.layoutOverride ? 'Page layout · custom' : 'Page layout' }
		]}
	>
		{#snippet children(value)}
			<div>
				{#if value === 'details'}
					<ProductDetailsForm bind:draft={draft!} {categories} {errors} />
				{:else if draft!.layoutOverride}
					<div class="layout-bar">
						<p><strong>Custom layout.</strong> <span class="muted">This product ignores the global layout.</span></p>
						<Button variant="secondary" size="sm" onclick={() => (resetOpen = true)}>
							<RotateCcw size={15} aria-hidden="true" />Reset to global
						</Button>
					</div>
					<LayoutEditor bind:layout={draft!.layoutOverride} product={preview} related={related.data ?? []} serverErrors={layoutErrors} />
				{:else}
					<div class="layout-bar">
						<p>
							<strong>Uses the global layout.</strong>
							<span class="muted">Changes to the <a href="/layout">global layout</a> apply here too.</span>
						</p>
						<Button size="sm" onclick={() => (draft!.layoutOverride = $state.snapshot(globalLayout))}>
							<LayoutTemplate size={15} aria-hidden="true" />Customize for this product
						</Button>
					</div>
					<div class="global-preview">
						<LayoutPreview layout={globalLayout} product={preview} related={related.data ?? []} />
					</div>
				{/if}
			</div>
		{/snippet}
	</Tabs>

	<ConfirmDialog
		bind:open={resetOpen}
		title="Reset to the global layout?"
		description="This product’s custom layout is removed when you save, and it follows the global layout again."
		confirmLabel="Reset to global"
		onconfirm={() => {
			draft!.layoutOverride = null;
			layoutErrors = [];
			resetOpen = false;
		}}
	/>
	<ConfirmDialog
		bind:open={deleteOpen}
		title="Delete {product.name}?"
		description="It disappears from the store and from the product list. Past orders keep their line items."
		confirmLabel="Delete product"
		danger
		busy={deleteBusy}
		error={deleteError}
		onconfirm={remove}
	/>
{/if}

<style>
	.form-error {
		margin-bottom: var(--space-4);
	}
	.layout-bar {
		display: flex;
		flex-wrap: wrap;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-3);
		margin-bottom: var(--space-4);
		padding: var(--space-3) var(--space-4);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		font-size: var(--text-sm);
	}
	.layout-bar a {
		color: var(--color-accent-text);
	}
	.global-preview {
		display: flex;
		height: 48rem;
	}
	.global-preview > :global(*) {
		flex: 1;
	}
</style>
