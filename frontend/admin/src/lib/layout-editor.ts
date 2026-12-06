import type { Block, BlockProps, BlockType, BlockWidth, Layout } from '@shop/api';
import type { IconComponent } from '@shop/ui';
import Images from '@lucide/svelte/icons/images';
import LayoutGrid from '@lucide/svelte/icons/layout-grid';
import Megaphone from '@lucide/svelte/icons/megaphone';
import ShieldCheck from '@lucide/svelte/icons/shield-check';
import ShoppingBag from '@lucide/svelte/icons/shopping-bag';
import Table2 from '@lucide/svelte/icons/table-2';
import Text from '@lucide/svelte/icons/text';
import TextQuote from '@lucide/svelte/icons/text-quote';

/** The contract's limit; the API answers 400 (code 4005) above it. */
export const MAX_BLOCKS = 20;

type CatalogEntry<T extends BlockType> = {
	label: string;
	description: string;
	icon: IconComponent;
	width: BlockWidth;
	props: BlockProps[T];
};

/** The palette: every block type with the width and props a freshly added block starts with. */
export const blockCatalog: { [T in BlockType]: CatalogEntry<T> } = {
	gallery: {
		label: 'Gallery',
		description: 'Product images as a carousel or grid',
		icon: Images,
		width: 'half',
		props: { style: 'carousel' }
	},
	buyBox: {
		label: 'Buy box',
		description: 'Name, price, quantity and add to cart',
		icon: ShoppingBag,
		width: 'half',
		props: { showStock: true, showWishlist: true }
	},
	description: {
		label: 'Description',
		description: 'The product description',
		icon: Text,
		width: 'half',
		props: {}
	},
	specs: {
		label: 'Specifications',
		description: 'The product attributes as a table',
		icon: Table2,
		width: 'half',
		props: {}
	},
	richText: {
		label: 'Rich text',
		description: 'A titled paragraph of your own',
		icon: TextQuote,
		width: 'full',
		props: { title: 'From the studio', body: 'Tell the story behind this product.' }
	},
	banner: {
		label: 'Banner',
		description: 'A one-line announcement',
		icon: Megaphone,
		width: 'full',
		props: { text: 'Free shipping on orders over $75', tone: 'accent' }
	},
	related: {
		label: 'Related products',
		description: 'Products from the same category',
		icon: LayoutGrid,
		width: 'full',
		props: { limit: 4 }
	},
	trustBadges: {
		label: 'Trust badges',
		description: 'Short reassurances, such as free returns',
		icon: ShieldCheck,
		width: 'full',
		props: { items: ['Free shipping over $75', '30-day returns', 'Secure checkout'] }
	}
};

export const blockTypes = Object.keys(blockCatalog) as BlockType[];

function newId(layout: Layout): string {
	const taken = new Set(layout.blocks.map((b) => b.id));
	let id: string;
	do id = `b-${Math.random().toString(36).slice(2, 8)}`;
	while (taken.has(id));
	return id;
}

/** Inserts a block with the catalog defaults at `index` (the end by default). */
export function addBlock(layout: Layout, type: BlockType, index = layout.blocks.length): { layout: Layout; id: string } {
	const { width, props } = blockCatalog[type];
	const block = { id: newId(layout), type, width, props: structuredClone(props) } as Block;
	const blocks = layout.blocks.toSpliced(index, 0, block);
	return { layout: { blocks }, id: block.id };
}

/** Moves the block at `from` to `to`. Out-of-range moves leave the layout as it was. */
export function moveBlock(layout: Layout, from: number, to: number): Layout {
	const n = layout.blocks.length;
	if (from === to || from < 0 || to < 0 || from >= n || to >= n) return layout;
	const blocks = layout.blocks.toSpliced(from, 1);
	blocks.splice(to, 0, layout.blocks[from]!);
	return { blocks };
}

export function toggleWidth(layout: Layout, id: string): Layout {
	return {
		blocks: layout.blocks.map((b) => (b.id === id ? { ...b, width: b.width === 'full' ? 'half' : 'full' } : b))
	};
}

export function removeBlock(layout: Layout, id: string): Layout {
	return { blocks: layout.blocks.filter((b) => b.id !== id) };
}

/** The contract's rules, checked before saving so the person sees the problem before the API does. */
export function validateLayout(layout: Layout): string[] {
	const errors: string[] = [];
	const count = layout.blocks.length;
	if (count === 0) errors.push('Add at least one block.');
	if (count > MAX_BLOCKS) errors.push(`A layout holds at most ${MAX_BLOCKS} blocks; remove ${count - MAX_BLOCKS}.`);
	const seen = new Set<string>();
	for (const block of layout.blocks) {
		if (!block.id.trim()) errors.push(`A ${blockCatalog[block.type]?.label ?? block.type} block has no id.`);
		else if (seen.has(block.id)) errors.push(`Two blocks share the id “${block.id}”.`);
		seen.add(block.id);
		if (block.type === 'related' && !(block.props.limit >= 1 && block.props.limit <= 12))
			errors.push('Related products shows between 1 and 12 products.');
		if (block.type === 'banner' && !block.props.text.trim()) errors.push('A banner needs some text.');
		if (block.type === 'richText' && !block.props.body.trim()) errors.push('A rich text block needs a body.');
	}
	return errors;
}

/** One line about a block's settings, for the block list. */
export function blockSummary(block: Block): string {
	switch (block.type) {
		case 'gallery':
			return block.props.style === 'grid' ? 'Grid' : 'Carousel';
		case 'buyBox':
			return [block.props.showStock && 'stock', block.props.showWishlist && 'wishlist'].filter(Boolean).join(', ') || 'Price and cart only';
		case 'banner':
			return block.props.text;
		case 'richText':
			return block.props.title || block.props.body;
		case 'related':
			return `${block.props.title || 'You might also like'} · ${block.props.limit}`;
		case 'trustBadges':
			return `${block.props.items.length} badge${block.props.items.length === 1 ? '' : 's'}`;
		default:
			return block.props.title || '';
	}
}

/** Stable text for the unsaved-changes check. */
export const snapshot = (value: unknown) => JSON.stringify(value);
