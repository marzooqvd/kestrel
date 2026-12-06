<script lang="ts">
	import { formatMoney } from '../format';

	type Props = {
		/** Integer minor units, like the API's priceCents. */
		cents: number;
		/** Lowercase or uppercase ISO code, such as 'usd'. */
		currency: string;
		size?: 'sm' | 'md' | 'lg' | 'xl';
		locale?: string;
		class?: string;
	};

	let { cents, currency, size = 'md', locale, class: className }: Props = $props();
</script>

<span class={['price', size, className]}>{formatMoney(cents, currency, locale)}</span>

<style>
	.price {
		font-variant-numeric: tabular-nums;
		font-weight: var(--weight-medium);
		letter-spacing: var(--tracking-snug);
		white-space: nowrap;
	}
	.sm {
		font-size: var(--text-sm);
	}
	.md {
		font-size: var(--text-md);
	}
	.lg {
		font-size: var(--text-xl);
	}
	.xl {
		font-family: var(--font-display);
		font-optical-sizing: auto;
		font-size: var(--text-3xl);
		font-weight: 420;
		letter-spacing: var(--tracking-tight);
		font-variant-numeric: lining-nums tabular-nums;
	}
</style>
