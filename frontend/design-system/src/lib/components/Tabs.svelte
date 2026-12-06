<script module lang="ts">
	export type TabItem = { value: string; label: string; count?: number; disabled?: boolean };
</script>

<script lang="ts">
	import type { Snippet } from 'svelte';

	type Props = {
		items: TabItem[];
		value?: string;
		onchange?: (value: string) => void;
		label?: string;
		class?: string;
		/** The panel for the selected tab. */
		children?: Snippet<[string]>;
	};

	const uid = $props.id();
	let {
		items,
		value = $bindable(items[0]?.value),
		onchange,
		label,
		class: className,
		children
	}: Props = $props();

	const tabs: HTMLButtonElement[] = $state([]);

	function select(next: string) {
		if (next === value) return;
		value = next;
		onchange?.(next);
	}

	function onkeydown(event: KeyboardEvent, index: number) {
		const enabled = items.map((item, i) => (item.disabled ? -1 : i)).filter((i) => i >= 0);
		const at = enabled.indexOf(index);
		const target = {
			ArrowRight: enabled[(at + 1) % enabled.length],
			ArrowLeft: enabled[(at - 1 + enabled.length) % enabled.length],
			Home: enabled[0],
			End: enabled.at(-1)
		}[event.key];
		if (target === undefined) return;
		event.preventDefault();
		tabs[target]?.focus();
		select(items[target]!.value);
	}
</script>

<div class={['tabs', className]}>
	<div class="list" role="tablist" aria-label={label}>
		{#each items as item, i (item.value)}
			{@const selected = item.value === value}
			<button
				bind:this={tabs[i]}
				type="button"
				role="tab"
				id="{uid}-tab-{item.value}"
				aria-selected={selected}
				aria-controls="{uid}-panel"
				tabindex={selected ? 0 : -1}
				disabled={item.disabled}
				class="tab"
				onclick={() => select(item.value)}
				onkeydown={(e) => onkeydown(e, i)}
			>
				{item.label}
				{#if item.count !== undefined}<span class="count">{item.count}</span>{/if}
			</button>
		{/each}
	</div>
	{#if children && value !== undefined}
		<div class="panel" role="tabpanel" id="{uid}-panel" aria-labelledby="{uid}-tab-{value}" tabindex="0">
			{@render children(value)}
		</div>
	{/if}
</div>

<style>
	.list {
		display: flex;
		gap: var(--space-6);
		border-bottom: 1px solid var(--color-border);
		overflow-x: auto;
		scrollbar-width: none;
	}
	.tab {
		position: relative;
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		padding: var(--space-3) 0;
		margin-bottom: -1px;
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		color: var(--color-text-muted);
		white-space: nowrap;
		border-radius: var(--radius-xs);
		transition: color var(--duration-fast) var(--ease-out);
	}
	.tab::after {
		content: '';
		position: absolute;
		left: 0;
		right: 0;
		bottom: 0;
		height: 2px;
		border-radius: 2px 2px 0 0;
		background: var(--color-text);
		transform: scaleX(0);
		transition: transform var(--duration-base) var(--ease-out);
	}
	.tab:hover:not(:disabled) {
		color: var(--color-text);
	}
	.tab[aria-selected='true'] {
		color: var(--color-text);
	}
	.tab[aria-selected='true']::after {
		transform: scaleX(1);
	}
	.tab:disabled {
		color: var(--color-text-disabled);
	}
	.count {
		min-width: 1.25rem;
		padding: 0 var(--space-1-5);
		border-radius: var(--radius-full);
		background: var(--color-surface-sunken);
		color: var(--color-text-muted);
		font-size: var(--text-2xs);
		line-height: 1.25rem;
		text-align: center;
		font-variant-numeric: tabular-nums;
	}
	.panel {
		padding-top: var(--space-6);
	}
	.panel:focus-visible {
		box-shadow: none;
	}
</style>
