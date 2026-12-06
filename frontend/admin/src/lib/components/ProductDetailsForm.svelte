<script lang="ts">
	import type { Category } from '@shop/api';
	import { Card, Field, Input, Select, Switch, Textarea } from '@shop/ui';
	import { categoryOptions } from '#lib/categories.ts';
	import { currencies, type ProductDraft } from '#lib/product-form.ts';
	import AttributesField from './AttributesField.svelte';
	import ImagesField from './ImagesField.svelte';

	type Props = {
		draft: ProductDraft;
		categories: Category[];
		/** Keyed by the API's field names, from client checks or the ProblemDetail. */
		errors: Record<string, string>;
	};
	let { draft = $bindable(), categories, errors }: Props = $props();

	const symbol = $derived(
		new Intl.NumberFormat('en-US', { style: 'currency', currency: draft.currency.toUpperCase() })
			.formatToParts(0)
			.find((part) => part.type === 'currency')?.value
	);
</script>

<div class="form">
	<div class="main">
		<Card title="Basics">
			<div class="fields">
				<Field label="Name" required error={errors.name}>
					<Input bind:value={draft.name} placeholder="Hearth Stoneware Pitcher" />
				</Field>
				<Field label="Slug" hint="The product’s web address. Leave blank to derive it from the name." error={errors.slug}>
					<Input bind:value={draft.slug} placeholder="hearth-stoneware-pitcher" spellcheck={false} />
				</Field>
				<Field label="Description" hint="Plain text. Blank lines start a new paragraph." error={errors.description}>
					<Textarea bind:value={draft.description} rows={6} />
				</Field>
			</div>
		</Card>

		<Card title="Images">
			<ImagesField bind:images={draft.images} error={errors.images} />
		</Card>

		<Card title="Attributes" description="Shown in the specifications block, in this order.">
			<AttributesField bind:attributes={draft.attributes} error={errors.attributes} />
		</Card>
	</div>

	<div class="side">
		<Card title="Status">
			<Switch bind:checked={draft.active}>{draft.active ? 'Active' : 'Inactive'}</Switch>
			<p class="subtle hint">{draft.active ? 'Visible in the store.' : 'Hidden from the store. Staff still see it here.'}</p>
		</Card>

		<Card title="Pricing and stock">
			<div class="fields">
				<div class="price">
					<Field label="Price" required error={errors.priceCents}>
						<Input bind:value={draft.price} inputmode="decimal" placeholder="0.00">
							{#snippet leading()}{symbol}{/snippet}
						</Input>
					</Field>
					<Field label="Currency" error={errors.currency}>
						<Select bind:value={draft.currency} options={currencies} />
					</Field>
				</div>
				<Field label="Stock" required error={errors.stock}>
					<Input bind:value={draft.stock} inputmode="numeric" />
				</Field>
			</div>
		</Card>

		<Card title="Category">
			<Field label="Category" hideLabel required error={errors.categoryId}>
				<Select bind:value={draft.categoryId} placeholder="Choose a category" options={categoryOptions(categories)} />
			</Field>
		</Card>
	</div>
</div>

<style>
	.form {
		display: grid;
		gap: var(--space-4);
		align-items: start;
	}
	@media (min-width: 1100px) {
		.form {
			grid-template-columns: minmax(0, 1fr) 20rem;
		}
	}
	.main,
	.side {
		display: grid;
		gap: var(--space-4);
		min-width: 0;
	}
	.fields {
		display: grid;
		gap: var(--space-5);
	}
	.price {
		display: grid;
		grid-template-columns: minmax(0, 1fr) 6.5rem;
		gap: var(--space-3);
	}
	.hint {
		margin-top: var(--space-2);
	}
</style>
