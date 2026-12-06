import type { Component } from 'svelte';
import type { BlockType } from '@shop/api';
import type { BlockComponentProps } from '../types';
import BannerBlock from './BannerBlock.svelte';
import BuyBoxBlock from './BuyBoxBlock.svelte';
import DescriptionBlock from './DescriptionBlock.svelte';
import GalleryBlock from './GalleryBlock.svelte';
import RelatedBlock from './RelatedBlock.svelte';
import RichTextBlock from './RichTextBlock.svelte';
import SpecsBlock from './SpecsBlock.svelte';
import TrustBadgesBlock from './TrustBadgesBlock.svelte';

export const blockComponents: { [T in BlockType]: Component<BlockComponentProps<T>> } = {
	gallery: GalleryBlock,
	buyBox: BuyBoxBlock,
	description: DescriptionBlock,
	specs: SpecsBlock,
	richText: RichTextBlock,
	banner: BannerBlock,
	related: RelatedBlock,
	trustBadges: TrustBadgesBlock
};
