<script lang="ts">
	import { STORE_CURRENCY } from '@shop/api';
	import { formatMoney } from '@shop/ui';

	type Props = { data: { date: string; revenueCents: number }[] };
	let { data }: Props = $props();

	const height = 220;
	const pad = { top: 12, right: 4, bottom: 26, left: 52 };
	let width = $state(640);

	const compact = $derived(
		new Intl.NumberFormat('en-US', { style: 'currency', currency: STORE_CURRENCY.toUpperCase(), notation: 'compact', maximumFractionDigits: 1 })
	);
	const dayLabel = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', timeZone: 'UTC' });
	const dayLong = new Intl.DateTimeFormat('en-US', { weekday: 'short', month: 'short', day: 'numeric', timeZone: 'UTC' });

	/** Four gridlines at round values: the step is 1, 2, 2.5 or 5 times a power of ten. */
	const ticks = $derived.by(() => {
		const max = Math.max(...data.map((d) => d.revenueCents), 100);
		const raw = max / 4;
		const pow = 10 ** Math.floor(Math.log10(raw));
		const step = [1, 2, 2.5, 5, 10].map((m) => m * pow).find((s) => s >= raw)!;
		return Array.from({ length: Math.ceil(max / step) + 1 }, (_, i) => i * step);
	});
	const top = $derived(ticks.at(-1)!);
	const plotW = $derived(Math.max(width - pad.left - pad.right, 100));
	const plotH = height - pad.top - pad.bottom;
	const slot = $derived(plotW / Math.max(data.length, 1));
	const gap = $derived(Math.max(2, slot * 0.3));
	const barW = $derived(Math.max(slot - gap, 1));
	const y = (cents: number) => pad.top + plotH - (cents / top) * plotH;

	/** A bar with 4px rounded top corners, square on the baseline. */
	function bar(i: number, cents: number): string {
		const x = pad.left + i * slot + gap / 2;
		const h = Math.max((cents / top) * plotH, 0);
		const r = Math.min(4, barW / 2, h);
		const base = pad.top + plotH;
		return `M${x},${base} V${base - h + r} Q${x},${base - h} ${x + r},${base - h} H${x + barW - r} Q${x + barW},${base - h} ${x + barW},${base - h + r} V${base} Z`;
	}

	let active = $state<number | null>(null);
	const activePoint = $derived(active === null ? null : data[active]);
</script>

<div class="chart" bind:clientWidth={width}>
	<svg {width} {height} aria-hidden="true" onpointerleave={() => (active = null)}>
		{#each ticks as tick (tick)}
			<line class="grid" x1={pad.left} x2={width - pad.right} y1={y(tick)} y2={y(tick)} />
			<text class="axis" x={pad.left - 8} y={y(tick)} dy="0.32em" text-anchor="end">{compact.format(tick / 100)}</text>
		{/each}
		{#each data as point, i (point.date)}
			<path class={['bar', { dim: active !== null && active !== i }]} d={bar(i, point.revenueCents)} />
			<rect
				class="hit"
				x={pad.left + i * slot}
				y={pad.top}
				width={slot}
				height={plotH}
				role="presentation"
				onpointerenter={() => (active = i)}
			/>
			<!-- A label every 7 days, counted back from the latest day so the last bar is always labelled. -->
			{#if (data.length - 1 - i) % 7 === 0}
				<text class="axis" x={pad.left + i * slot + slot / 2} y={height - 6} text-anchor="middle">
					{dayLabel.format(new Date(point.date))}
				</text>
			{/if}
		{/each}
	</svg>
	{#if activePoint && active !== null}
		<div
			class="tooltip"
			style:left="{pad.left + active * slot + slot / 2}px"
			style:top="{y(activePoint.revenueCents)}px"
		>
			<span class="subtle">{dayLong.format(new Date(activePoint.date))}</span>
			<strong class="num">{formatMoney(activePoint.revenueCents, STORE_CURRENCY)}</strong>
		</div>
	{/if}

	<!-- A table ignores height, so the visually hidden box wraps it rather than sitting on it. -->
	<div class="k-sr-only">
		<table>
			<caption>Revenue per day, last 30 days</caption>
			<thead><tr><th scope="col">Day</th><th scope="col">Revenue</th></tr></thead>
			<tbody>
				{#each data as point (point.date)}
					<tr><td>{dayLong.format(new Date(point.date))}</td><td>{formatMoney(point.revenueCents, STORE_CURRENCY)}</td></tr>
				{/each}
			</tbody>
		</table>
	</div>
</div>

<style>
	.chart {
		position: relative;
		width: 100%;
	}
	svg {
		overflow: visible;
	}
	.grid {
		stroke: var(--color-border-subtle);
		stroke-width: 1;
	}
	.axis {
		fill: var(--color-text-subtle);
		font-size: var(--text-2xs);
		font-variant-numeric: tabular-nums;
	}
	.bar {
		fill: var(--color-accent);
		transition: opacity var(--duration-fast) var(--ease-out);
	}
	.bar.dim {
		opacity: 0.35;
	}
	.hit {
		fill: transparent;
	}
	.tooltip {
		position: absolute;
		display: grid;
		gap: var(--space-0-5);
		padding: var(--space-1-5) var(--space-2-5);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-md);
		background: var(--color-surface);
		box-shadow: var(--shadow-md);
		font-size: var(--text-sm);
		white-space: nowrap;
		transform: translate(-50%, calc(-100% - 8px));
		pointer-events: none;
	}
</style>
