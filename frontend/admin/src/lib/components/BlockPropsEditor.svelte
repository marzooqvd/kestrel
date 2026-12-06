<script lang="ts">
	import type { Block } from '@shop/api';
	import { Field, Input, Select, Switch, Textarea } from '@shop/ui';

	let { block = $bindable() }: { block: Block } = $props();

	// Trust badges are edited as one per line; the text keeps what's typed, the items drop blank lines.
	let badgeText = $state(block.type === 'trustBadges' ? block.props.items.join('\n') : '');
</script>

<div class="props">
	{#if block.type === 'gallery'}
		<Field label="Style">
			<Select
				bind:value={block.props.style}
				options={[
					{ value: 'carousel', label: 'Carousel, one image at a time' },
					{ value: 'grid', label: 'Grid of all images' }
				]}
			/>
		</Field>
	{:else if block.type === 'buyBox'}
		<Switch bind:checked={block.props.showStock}>Show stock level</Switch>
		<Switch bind:checked={block.props.showWishlist}>Show wishlist button</Switch>
	{:else if block.type === 'description'}
		<Field label="Title" hint="Leave blank for “Description”.">
			<Input bind:value={block.props.title} placeholder="Description" />
		</Field>
	{:else if block.type === 'specs'}
		<Field label="Title" hint="Leave blank for “Specifications”. Rows come from the product’s attributes.">
			<Input bind:value={block.props.title} placeholder="Specifications" />
		</Field>
	{:else if block.type === 'richText'}
		<Field label="Title" hint="Optional.">
			<Input bind:value={block.props.title} />
		</Field>
		<Field label="Body" hint="Plain text. Line breaks are kept." required>
			<Textarea bind:value={block.props.body} rows={4} />
		</Field>
	{:else if block.type === 'banner'}
		<Field label="Text" required>
			<Input bind:value={block.props.text} />
		</Field>
		<Field label="Tone">
			<Select
				bind:value={block.props.tone}
				options={[
					{ value: 'accent', label: 'Accent' },
					{ value: 'info', label: 'Info' },
					{ value: 'success', label: 'Success' },
					{ value: 'warning', label: 'Warning' }
				]}
			/>
		</Field>
	{:else if block.type === 'related'}
		{@const props = block.props}
		<Field label="Title" hint="Leave blank for “You might also like”.">
			<Input bind:value={props.title} placeholder="You might also like" />
		</Field>
		<Field label="Products to show" hint="Between 1 and 12.">
			<Input
				type="number"
				min="1"
				max="12"
				value={props.limit}
				oninput={(e) => (props.limit = e.currentTarget.valueAsNumber)}
			/>
		</Field>
	{:else if block.type === 'trustBadges'}
		{@const props = block.props}
		<Field label="Badges" hint="One per line, such as “30-day returns”.">
			<Textarea
				bind:value={badgeText}
				rows={4}
				oninput={() => (props.items = badgeText.split('\n').map((line) => line.trim()).filter(Boolean))}
			/>
		</Field>
	{/if}
</div>

<style>
	.props {
		display: grid;
		gap: var(--space-4);
	}
</style>
