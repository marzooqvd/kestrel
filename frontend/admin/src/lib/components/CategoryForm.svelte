<script lang="ts">
	import { ApiError, type Category, type CategoryInput } from '@shop/api';
	import { Alert, Button, Field, Input, Modal, Select, Spinner, Textarea, toast } from '@shop/ui';
	import ImagePlus from '@lucide/svelte/icons/image-plus';
	import { api } from '#lib/api.ts';
	import { errorMessage } from '#lib/resource.svelte.ts';

	type Props = {
		open: boolean;
		/** The category to edit, or null to create one. */
		category: Category | null;
		/** Preset parent when creating a subcategory. */
		parentId?: string | null;
		tree: Category[];
		onsaved: (category: Category) => void;
	};
	let { open = $bindable(), category, parentId = null, tree, onsaved }: Props = $props();

	const blank = (): CategoryInput => ({ name: '', slug: '', description: '', parentId: null, imageUrl: null, position: 0 });
	let form = $state(blank());
	let errors = $state<Record<string, string>>({});
	let formError = $state<string | null>(null);
	let saving = $state(false);
	let uploading = $state(false);
	let fileInput: HTMLInputElement;

	// Reset the form each time the dialog opens.
	$effect(() => {
		if (!open) return;
		errors = {};
		formError = null;
		form = category
			? { name: category.name, slug: category.slug, description: category.description ?? '', parentId: category.parentId, imageUrl: category.imageUrl, position: category.position }
			: { ...blank(), parentId, position: (parentId ? tree.find((c) => c.id === parentId)?.children.length : tree.length) ?? 0 };
	});

	const hasChildren = $derived(!!category?.children.length);
	// The contract allows two levels: a parent must be top-level, and never the category itself.
	const parentOptions = $derived([
		{ value: '', label: 'None, top-level category' },
		...tree.filter((c) => c.id !== category?.id).map((c) => ({ value: c.id, label: c.name }))
	]);

	async function upload(file: File | undefined) {
		if (!file) return;
		uploading = true;
		try {
			form.imageUrl = (await api.admin.upload(file)).url;
		} catch (e) {
			toast.error('Couldn’t upload the image', errorMessage(e));
		} finally {
			uploading = false;
			fileInput.value = '';
		}
	}

	async function save(event: SubmitEvent) {
		event.preventDefault();
		errors = {};
		formError = null;
		if (!form.name.trim()) {
			errors = { name: 'Give the category a name.' };
			return;
		}
		saving = true;
		const input: CategoryInput = {
			...form,
			name: form.name.trim(),
			slug: form.slug?.trim() || undefined,
			description: form.description?.trim() || null,
			parentId: form.parentId || null,
			position: Number(form.position) || 0
		};
		try {
			const saved = category ? await api.admin.categories.update(category.id, input) : await api.admin.categories.create(input);
			toast.success(category ? 'Category saved' : 'Category created', saved.name);
			open = false;
			onsaved(saved);
		} catch (e) {
			formError = errorMessage(e);
			if (e instanceof ApiError) errors = e.fieldErrors;
		} finally {
			saving = false;
		}
	}
</script>

<Modal bind:open title={category ? `Edit ${category.name}` : parentId ? 'New subcategory' : 'New category'} dismissible={false}>
	<form id="category-form" class="fields" onsubmit={save}>
		{#if formError}<Alert tone="danger">{formError}</Alert>{/if}
		<Field label="Name" required error={errors.name}>
			<Input bind:value={form.name} />
		</Field>
		<Field label="Slug" hint="Leave blank to derive it from the name." error={errors.slug}>
			<Input bind:value={form.slug} spellcheck={false} />
		</Field>
		<Field label="Description" error={errors.description}>
			<Textarea bind:value={form.description} rows={3} />
		</Field>
		<div class="row">
			<Field
				label="Parent"
				hint={hasChildren ? 'It has subcategories, so it stays top-level.' : undefined}
				error={errors.parentId}
			>
				<Select
					value={form.parentId ?? ''}
					options={parentOptions}
					disabled={hasChildren}
					onchange={(e) => (form.parentId = e.currentTarget.value || null)}
				/>
			</Field>
			<Field label="Position" hint="Lower comes first." error={errors.position}>
				<Input type="number" min="0" value={form.position} oninput={(e) => (form.position = e.currentTarget.valueAsNumber)} />
			</Field>
		</div>
		<div class="image" role="group" aria-labelledby="category-image-label">
			<span class="label" id="category-image-label">Image</span>
			<div class="image-row">
				<div class="thumb">
					{#if uploading}<Spinner label="Uploading" />{:else if form.imageUrl}<img src={form.imageUrl} alt="" />{:else}<ImagePlus size={20} aria-hidden="true" />{/if}
				</div>
				<Button variant="secondary" size="sm" onclick={() => fileInput.click()}>{form.imageUrl ? 'Replace' : 'Upload'}</Button>
				{#if form.imageUrl}<Button variant="ghost" size="sm" onclick={() => (form.imageUrl = null)}>Remove</Button>{/if}
			</div>
			<input bind:this={fileInput} type="file" accept="image/jpeg,image/png,image/webp" hidden onchange={(e) => upload(e.currentTarget.files?.[0])} />
		</div>
	</form>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (open = false)}>Cancel</Button>
		<Button type="submit" form="category-form" loading={saving} disabled={uploading}>{category ? 'Save category' : 'Create category'}</Button>
	{/snippet}
</Modal>

<style>
	.fields {
		display: grid;
		gap: var(--space-5);
	}
	.row {
		display: grid;
		grid-template-columns: minmax(0, 1fr) 8rem;
		gap: var(--space-3);
		align-items: start;
	}
	.image {
		display: grid;
		gap: var(--space-2);
	}
	.label {
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.image-row {
		display: flex;
		align-items: center;
		gap: var(--space-3);
	}
	.thumb {
		display: grid;
		place-items: center;
		width: 3.5rem;
		height: 3.5rem;
		overflow: hidden;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-md);
		background: var(--color-surface-muted);
		color: var(--color-text-subtle);
	}
	.thumb img {
		width: 100%;
		height: 100%;
		object-fit: cover;
	}
</style>
