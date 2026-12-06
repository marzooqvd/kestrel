<script lang="ts">
	import { Button, IconButton, Input } from '@shop/ui';
	import Plus from '@lucide/svelte/icons/plus';
	import X from '@lucide/svelte/icons/x';

	type Attribute = { key: string; value: string };
	let { attributes = $bindable(), error }: { attributes: Attribute[]; error?: string } = $props();
</script>

<div class="attributes">
	{#if attributes.length}
		<div class="rows">
			<span class="subtle" aria-hidden="true">Name</span>
			<span class="subtle" aria-hidden="true">Value</span>
			<span></span>
			{#each attributes as attribute, i (i)}
				<Input size="sm" bind:value={attribute.key} aria-label="Attribute {i + 1} name" placeholder="Material" />
				<Input size="sm" bind:value={attribute.value} aria-label="Attribute {i + 1} value" placeholder="Stoneware" />
				<IconButton icon={X} label="Remove attribute {attribute.key || i + 1}" size="sm" onclick={() => (attributes = attributes.toSpliced(i, 1))} />
			{/each}
		</div>
	{/if}
	{#if error}<p class="error">{error}</p>{/if}
	<div>
		<Button variant="secondary" size="sm" onclick={() => (attributes = [...attributes, { key: '', value: '' }])}>
			<Plus size={15} aria-hidden="true" />Add attribute
		</Button>
	</div>
</div>

<style>
	.attributes {
		display: grid;
		gap: var(--space-3);
	}
	.rows {
		display: grid;
		grid-template-columns: minmax(0, 2fr) minmax(0, 3fr) auto;
		align-items: center;
		gap: var(--space-2);
	}
	.error {
		color: var(--color-danger-text);
		font-size: var(--text-xs);
	}
</style>
