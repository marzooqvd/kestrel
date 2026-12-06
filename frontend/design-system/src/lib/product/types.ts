import type { BlockProps, BlockType, ProductDetail, ProductSummary } from '@shop/api';

export type ProductLayoutContext = {
	product: ProductDetail;
	related: ProductSummary[];
	inWishlist: boolean;
	onAddToCart: (quantity: number) => unknown;
	onToggleWishlist: () => unknown;
	productHref: (product: ProductSummary) => string;
};

export type BlockComponentProps<T extends BlockType> = { props: BlockProps[T]; ctx: ProductLayoutContext };
