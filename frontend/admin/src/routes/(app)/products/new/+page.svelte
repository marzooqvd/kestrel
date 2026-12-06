<script lang="ts">
	import { ApiError, type Category } from '@shop/api';
	import { Alert, Button, Skeleton, toast } from '@shop/ui';
	import { goto } from '$app/navigation';
	import { api } from '#lib/api.ts';
	import { snapshot } from '#lib/layout-editor.ts';
	import { emptyDraft, toInput } from '#lib/product-form.ts';
	import { errorMessage } from '#lib/resource.svelte.ts';
	import { confirmLeavingWhen } from '#lib/unsaved.ts';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import ProductDetailsForm from '#lib/components/ProductDetailsForm.svelte';

	let draft = $state(emptyDraft());
	let pristine = snapshot(emptyDraft());
	let categories = $state<Category[]>();
	let errors = $state<Record<string, string>>({});
	let formError = $state<string | null>(null);
	let saving = $state(false);

	confirmLeavingWhen(() => snapshot(draft) !== pristine);
	api.admin.categories.list().then(
		(tree) => (categories = tree),
		(e) => (formError = errorMessage(e))
	);

	async function create() {
		formError = null;
		const result = toInput(draft);
		if ('errors' in result) {
			errors = result.errors;
			return;
		}
		errors = {};
		saving = true;
		try {
			const product = await api.admin.products.create(result.input);
			pristine = snapshot(draft);
			toast.success('Product created', product.name);
			await goto(`/products/${product.id}`, { replace: true });
		} catch (e) {
			formError = errorMessage(e);
			if (e instanceof ApiError) errors = e.fieldErrors;
		} finally {
			saving = false;
		}
	}
</script>

<PageHeader title="New product" back={{ href: '/products', label: 'Products' }}>
	{#snippet actions()}
		<Button variant="secondary" href="/products">Cancel</Button>
		<Button loading={saving} onclick={create}>Create product</Button>
	{/snippet}
</PageHeader>

{#if formError}
	<div class="form-error"><Alert tone="danger" title="The product wasn’t created">{formError}</Alert></div>
{/if}

{#if categories}
	<ProductDetailsForm bind:draft {categories} {errors} />
{:else if !formError}
	<Skeleton height="30rem" radius="xl" />
{/if}

<style>
	.form-error {
		margin-bottom: var(--space-4);
	}
</style>
