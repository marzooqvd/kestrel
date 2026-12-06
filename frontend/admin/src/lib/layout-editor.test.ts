import { describe, expect, it } from 'vitest';
import type { Layout } from '@shop/api';
import { addBlock, blockTypes, MAX_BLOCKS, moveBlock, removeBlock, toggleWidth, validateLayout } from './layout-editor.ts';

const layout: Layout = {
	blocks: [
		{ id: 'a', type: 'gallery', width: 'half', props: { style: 'carousel' } },
		{ id: 'b', type: 'buyBox', width: 'half', props: { showStock: true, showWishlist: true } },
		{ id: 'c', type: 'description', width: 'full', props: {} }
	]
};
const ids = (l: Layout) => l.blocks.map((b) => b.id);

describe('layout editor operations', () => {
	it('offers all eight block types in the palette', () => {
		expect(blockTypes.toSorted()).toEqual(
			['banner', 'buyBox', 'description', 'gallery', 'related', 'richText', 'specs', 'trustBadges'].toSorted()
		);
	});

	it('adds a block with a fresh unique id, at the end or at a position', () => {
		const end = addBlock(layout, 'banner');
		expect(end.layout.blocks).toHaveLength(4);
		expect(end.layout.blocks[3]).toMatchObject({ id: end.id, type: 'banner', props: { text: expect.any(String) } });
		expect(ids(layout)).not.toContain(end.id);

		const top = addBlock(layout, 'trustBadges', 0);
		expect(top.layout.blocks[0]!.type).toBe('trustBadges');
		expect(ids(layout)).toEqual(['a', 'b', 'c']); // the original is untouched
	});

	it('gives each added block its own props, so editing one never edits another', () => {
		const first = addBlock(layout, 'trustBadges');
		const second = addBlock(first.layout, 'trustBadges');
		const [x, y] = second.layout.blocks.slice(-2);
		expect(x!.props).not.toBe(y!.props);
	});

	it('moves blocks up and down and ignores moves past either end', () => {
		expect(ids(moveBlock(layout, 2, 0))).toEqual(['c', 'a', 'b']);
		expect(ids(moveBlock(layout, 0, 1))).toEqual(['b', 'a', 'c']);
		expect(ids(moveBlock(layout, 0, -1))).toEqual(['a', 'b', 'c']);
		expect(ids(moveBlock(layout, 2, 3))).toEqual(['a', 'b', 'c']);
	});

	it('toggles a block between full and half width', () => {
		const once = toggleWidth(layout, 'c');
		expect(once.blocks[2]!.width).toBe('half');
		expect(toggleWidth(once, 'c').blocks[2]!.width).toBe('full');
		expect(once.blocks[0]!.width).toBe('half');
	});

	it('deletes a block by id', () => {
		expect(ids(removeBlock(layout, 'b'))).toEqual(['a', 'c']);
	});
});

describe('layout validation', () => {
	it('accepts a valid layout', () => {
		expect(validateLayout(layout)).toEqual([]);
	});

	it('rejects an empty layout and more than 20 blocks', () => {
		expect(validateLayout({ blocks: [] })).toHaveLength(1);
		let big = layout;
		while (big.blocks.length <= MAX_BLOCKS) big = addBlock(big, 'description').layout;
		expect(big.blocks).toHaveLength(21);
		expect(validateLayout(big).join(' ')).toMatch(/at most 20/);
		expect(validateLayout(removeBlock(big, big.blocks[0]!.id))).toEqual([]);
	});

	it('rejects duplicate and missing ids', () => {
		const dup: Layout = { blocks: [...layout.blocks, { ...layout.blocks[0]!, width: 'full' }] };
		expect(validateLayout(dup).join(' ')).toMatch(/share the id/);
		const blank: Layout = { blocks: [{ ...layout.blocks[0]!, id: '' }] };
		expect(validateLayout(blank).join(' ')).toMatch(/no id/);
	});

	it('rejects a related block outside 1 to 12 products', () => {
		const related = (limit: number): Layout => ({ blocks: [{ id: 'r', type: 'related', width: 'full', props: { limit } }] });
		expect(validateLayout(related(0))).toHaveLength(1);
		expect(validateLayout(related(13))).toHaveLength(1);
		expect(validateLayout(related(12))).toEqual([]);
	});
});
