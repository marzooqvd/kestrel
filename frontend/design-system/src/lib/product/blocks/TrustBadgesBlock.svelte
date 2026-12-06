<script lang="ts">
	import BadgeCheck from '@lucide/svelte/icons/badge-check';
	import Leaf from '@lucide/svelte/icons/leaf';
	import Lock from '@lucide/svelte/icons/lock';
	import RotateCcw from '@lucide/svelte/icons/rotate-ccw';
	import ShieldCheck from '@lucide/svelte/icons/shield-check';
	import Truck from '@lucide/svelte/icons/truck';
	import type { IconComponent } from '../../types';
	import type { BlockComponentProps } from '../types';

	let { props }: BlockComponentProps<'trustBadges'> = $props();

	// Badges are free text, so pick an icon from the words in them.
	const icons: [RegExp, IconComponent][] = [
		[/ship|deliver/i, Truck],
		[/return|exchange|refund/i, RotateCcw],
		[/warrant|guarant/i, ShieldCheck],
		[/secure|payment|checkout/i, Lock],
		[/sustain|eco|organic|recycl/i, Leaf]
	];
	const iconFor = (text: string) => icons.find(([pattern]) => pattern.test(text))?.[1] ?? BadgeCheck;
</script>

{#if props.items.length}
	<ul class="badges" role="list">
		{#each props.items as item, i (i)}
			{@const Icon = iconFor(item)}
			<li>
				<span class="icon"><Icon size={18} aria-hidden="true" /></span>
				<span>{item}</span>
			</li>
		{/each}
	</ul>
{/if}

<style>
	.badges {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(min(13rem, 100%), 1fr));
		gap: var(--space-3);
		margin: 0;
	}
	li {
		display: flex;
		align-items: center;
		gap: var(--space-3);
		padding: var(--space-4);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.icon {
		display: grid;
		place-items: center;
		flex: none;
		width: 2.25rem;
		height: 2.25rem;
		border-radius: var(--radius-full);
		background: var(--color-accent-subtle);
		color: var(--color-accent);
	}
</style>
