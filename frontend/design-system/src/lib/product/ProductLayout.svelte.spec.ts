import { describe, expect, it } from 'vitest';
import { page } from 'vitest/browser';
import { render } from 'vitest-browser-svelte';
import type { Block, ProductDetail } from '@shop/api';
import ProductLayout from './ProductLayout.svelte';

function productWith(blocks: unknown[]): ProductDetail {
	return {
		id: 'p1',
		slug: 'pitcher',
		name: 'Hearth Pitcher',
		priceCents: 6800,
		currency: 'usd',
		stock: 4,
		lowStock: true,
		imageUrl: null,
		category: { id: 'c1', name: 'Kitchen', slug: 'kitchen' },
		subcategory: null,
		description: 'Thrown by hand.',
		images: [],
		attributes: { Material: 'Stoneware' },
		// Cast: the API may send block types this build doesn't know.
		layout: { blocks: blocks as Block[] }
	};
}

const handlers = { related: [], inWishlist: false, onAddToCart: () => {}, onToggleWishlist: () => {} };

describe('ProductLayout', () => {
	it('renders blocks in layout order and skips unknown types', async () => {
		const { container } = await render(ProductLayout, {
			...handlers,
			product: productWith([
				{ id: 'a', type: 'richText', width: 'full', props: { title: 'Our story', body: 'One' } },
				{ id: 'x', type: 'hologram', width: 'full', props: {} },
				{ id: 'b', type: 'banner', width: 'full', props: { text: 'Free shipping', tone: 'info' } },
				{ id: 'y', type: 'toString', width: 'half', props: {} },
				{ id: 'c', type: 'specs', width: 'half', props: { title: 'Details' } }
			])
		});

		await expect.element(page.getByRole('heading', { name: 'Details' })).toBeVisible();
		const rendered = [...container.querySelectorAll<HTMLElement>('[data-block-id]')].map((el) => el.dataset.blockId);
		expect(rendered).toEqual(['a', 'b', 'c']);
		const text = container.textContent ?? '';
		expect(text.indexOf('Our story')).toBeLessThan(text.indexOf('Free shipping'));
		expect(text.indexOf('Free shipping')).toBeLessThan(text.indexOf('Stoneware'));
	});
});
