<script lang="ts">
	import Minus from '@lucide/svelte/icons/minus';
	import Plus from '@lucide/svelte/icons/plus';

	type Props = {
		value?: number;
		min?: number;
		max?: number;
		size?: 'sm' | 'md' | 'lg';
		disabled?: boolean;
		/** Accessible name for the number field. */
		label?: string;
		onchange?: (value: number) => void;
		class?: string;
	};

	let {
		value = $bindable(1),
		min = 1,
		max = Infinity,
		size = 'md',
		disabled = false,
		label = 'Quantity',
		onchange,
		class: className
	}: Props = $props();

	function set(next: number) {
		const clamped = Math.min(max, Math.max(min, Math.round(Number.isFinite(next) ? next : min)));
		if (clamped !== value) {
			value = clamped;
			onchange?.(clamped);
		}
	}
</script>

<div class={['qty', size, className]} data-disabled={disabled || undefined}>
	<button
		type="button"
		aria-label="Decrease {label.toLowerCase()}"
		disabled={disabled || value <= min}
		onclick={() => set(value - 1)}
	>
		<Minus size={14} aria-hidden="true" />
	</button>
	<input
		type="number"
		inputmode="numeric"
		aria-label={label}
		{min}
		max={Number.isFinite(max) ? max : undefined}
		{disabled}
		{value}
		onchange={(e) => {
			set(e.currentTarget.valueAsNumber);
			e.currentTarget.value = String(value);
		}}
	/>
	<button
		type="button"
		aria-label="Increase {label.toLowerCase()}"
		disabled={disabled || value >= max}
		onclick={() => set(value + 1)}
	>
		<Plus size={14} aria-hidden="true" />
	</button>
</div>

<style>
	.qty {
		--h: var(--control-h-md);
		--r: var(--radius-md);
		display: inline-flex;
		align-items: stretch;
		height: var(--h);
		border: 1px solid var(--color-border-strong);
		border-radius: var(--r);
		background: var(--color-surface);
		box-shadow: var(--shadow-xs);
		transition:
			border-color var(--duration-fast) var(--ease-out),
			box-shadow var(--duration-fast) var(--ease-out);
	}
	.qty:focus-within {
		border-color: var(--color-accent);
		box-shadow: var(--focus-ring-soft);
	}
	.sm {
		--h: var(--control-h-sm);
		--r: var(--radius-sm);
	}
	.lg {
		--h: var(--control-h-lg);
		--r: var(--radius-lg);
	}
	[data-disabled] {
		background: var(--color-surface-muted);
		box-shadow: none;
	}
	button {
		display: grid;
		place-items: center;
		width: var(--h);
		color: var(--color-text-muted);
		transition:
			color var(--duration-fast),
			background-color var(--duration-fast);
	}
	button:first-child {
		border-radius: calc(var(--r) - 1px) 0 0 calc(var(--r) - 1px);
	}
	button:last-child {
		border-radius: 0 calc(var(--r) - 1px) calc(var(--r) - 1px) 0;
	}
	button:hover:not(:disabled) {
		color: var(--color-text);
		background: var(--color-fill-hover);
	}
	button:disabled {
		color: var(--color-text-disabled);
	}
	button:focus-visible {
		box-shadow: none;
		background: var(--color-fill-active);
	}
	input {
		width: 2.75rem;
		border: 0;
		background: transparent;
		text-align: center;
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
		font-variant-numeric: tabular-nums;
		appearance: textfield;
		-moz-appearance: textfield;
	}
	input:focus-visible {
		outline: none;
		box-shadow: none;
	}
	input::-webkit-inner-spin-button,
	input::-webkit-outer-spin-button {
		-webkit-appearance: none;
		margin: 0;
	}
</style>
