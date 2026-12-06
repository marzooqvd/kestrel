<script lang="ts">
	import TrendingDown from '@lucide/svelte/icons/trending-down';
	import TrendingUp from '@lucide/svelte/icons/trending-up';
	import type { IconComponent } from '../types';

	type Props = {
		label: string;
		/** Already formatted, such as formatMoney(...) or a count. */
		value: string;
		icon?: IconComponent;
		/** Change against the previous period, such as '+12.4%'. */
		delta?: string;
		trend?: 'up' | 'down' | 'flat';
		/** Small text after the delta, such as 'vs last month'. */
		hint?: string;
		class?: string;
	};

	let { label, value, icon: Icon, delta, trend = 'flat', hint, class: className }: Props = $props();
</script>

<div class={['stat', className]}>
	<div class="top">
		<span class="label">{label}</span>
		{#if Icon}<span class="icon"><Icon size={16} aria-hidden="true" /></span>{/if}
	</div>
	<p class="value">{value}</p>
	{#if delta || hint}
		<p class="meta">
			{#if delta}
				<span class={['delta', trend]}>
					{#if trend === 'up'}<TrendingUp size={14} aria-hidden="true" />{/if}
					{#if trend === 'down'}<TrendingDown size={14} aria-hidden="true" />{/if}
					{delta}
				</span>
			{/if}
			{#if hint}<span class="hint">{hint}</span>{/if}
		</p>
	{/if}
</div>

<style>
	.stat {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		min-width: 0;
		padding: var(--space-5);
		background: var(--color-surface);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-xl);
		box-shadow: var(--shadow-sm);
	}
	.top {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-2);
	}
	.label {
		font-size: var(--text-sm);
		color: var(--color-text-muted);
	}
	.icon {
		display: grid;
		place-items: center;
		width: 2rem;
		height: 2rem;
		border-radius: var(--radius-md);
		background: var(--color-surface-muted);
		border: 1px solid var(--color-border-subtle);
		color: var(--color-text-muted);
	}
	.value {
		font-family: var(--font-display);
		font-optical-sizing: auto;
		font-size: var(--text-3xl);
		font-weight: 420;
		line-height: var(--leading-tight);
		letter-spacing: var(--tracking-tight);
		font-variant-numeric: lining-nums tabular-nums;
	}
	.meta {
		display: flex;
		align-items: center;
		gap: var(--space-2);
		font-size: var(--text-xs);
	}
	.delta {
		display: inline-flex;
		align-items: center;
		gap: var(--space-1);
		font-weight: var(--weight-medium);
		color: var(--color-text-muted);
	}
	.up {
		color: var(--color-success-text);
	}
	.down {
		color: var(--color-danger-text);
	}
	.hint {
		color: var(--color-text-muted);
	}
</style>
