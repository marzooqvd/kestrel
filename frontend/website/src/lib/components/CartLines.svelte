<script module lang="ts">
	import type { CartLine } from '@shop/api';
	import { stockStatus, type Tone } from '@shop/ui';

	/** What the shopper needs to know about a line's stock, or null when there's plenty. */
	export function lineStock({ product, quantity }: CartLine): { tone: Tone; label: string; blocksCheckout: boolean } | null {
		if (product.stock <= 0) return { tone: 'danger', label: 'Sold out. Remove it to check out.', blocksCheckout: true };
		if (quantity > product.stock)
			return { tone: 'warning', label: `Only ${product.stock} left. Lower the quantity to check out.`, blocksCheckout: true };
		const status = stockStatus(product.stock);
		return status.tone === 'success' ? null : { ...status, blocksCheckout: false };
	}
</script>

<script lang="ts">
	import { Button, Price, ProductImage, QuantityInput } from '@shop/ui';
	import { cart, setCartQuantity } from '#lib/state.svelte.ts';

	let { compact = false }: { compact?: boolean } = $props();
</script>

<ul role="list" class={['lines', { compact }]}>
	{#each cart.cart.items as line (line.product.id)}
		{@const product = line.product}
		{@const stock = lineStock(line)}
		<li class="line">
			<a href="/products/{product.slug}" class="thumb" tabindex="-1" aria-hidden="true">
				<ProductImage src={product.imageUrl} alt="" ratio="1" />
			</a>
			<div class="info">
				<div class="top">
					<div>
						<a href="/products/{product.slug}" class="name">{product.name}</a>
						<p class="meta">
							{product.subcategory?.name ?? product.category.name} ·
							<Price cents={product.priceCents} currency={product.currency} size="sm" />
						</p>
					</div>
					<Price cents={line.lineTotalCents} currency={product.currency} class="line-total" />
				</div>
				{#if stock}<p class={['stock', `k-tone-${stock.tone}`]}>{stock.label}</p>{/if}
				<div class="controls">
					<QuantityInput
						size="sm"
						value={line.quantity}
						max={product.stock}
						label="Quantity of {product.name}"
						disabled={cart.syncing}
						onchange={(quantity) => setCartQuantity(product, quantity)}
					/>
					<Button variant="ghost" size="sm" disabled={cart.syncing} onclick={() => setCartQuantity(product, 0)}>
						Remove<span class="k-sr-only"> {product.name}</span>
					</Button>
				</div>
			</div>
		</li>
	{/each}
</ul>

<style>
	.lines {
		display: flex;
		flex-direction: column;
	}
	.line {
		display: grid;
		grid-template-columns: 5.5rem 1fr;
		gap: var(--space-4);
		padding-block: var(--space-5);
		border-bottom: 1px solid var(--color-border-subtle);
	}
	.line:first-child {
		padding-top: 0;
	}
	.compact .line {
		grid-template-columns: 4.5rem 1fr;
		padding-block: var(--space-4);
	}
	.thumb {
		display: block;
	}
	.info {
		display: flex;
		flex-direction: column;
		gap: var(--space-2);
		min-width: 0;
	}
	.top {
		display: flex;
		justify-content: space-between;
		align-items: flex-start;
		gap: var(--space-3);
	}
	.name {
		font-weight: var(--weight-medium);
		text-decoration: none;
		line-height: var(--leading-snug);
	}
	.name:hover {
		text-decoration: underline;
	}
	.meta {
		display: flex;
		flex-wrap: wrap;
		align-items: baseline;
		gap: var(--space-1);
		margin-top: var(--space-0-5);
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.top :global(.line-total) {
		flex: none;
		font-weight: var(--weight-medium);
	}
	.stock {
		font-size: var(--text-xs);
		font-weight: var(--weight-medium);
		color: var(--tone-text);
	}
	.controls {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: var(--space-2);
	}
	@media (min-width: 640px) {
		.line {
			grid-template-columns: 7rem 1fr;
			gap: var(--space-5);
		}
	}
</style>
