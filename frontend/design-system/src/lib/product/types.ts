import type { BlockProps, BlockType, ProductDetail, ProductSummary } from '@shop/api';

/** Everything a block may need besides its own props. ProductLayout builds it once per render. */
export type ProductLayoutContext = {
	product: ProductDetail;
	related: ProductSummary[];
	inWishlist: boolean;
	/** May return a promise; the buy box shows a spinner until it settles. */
	onAddToCart: (quantity: number) => unknown;
	onToggleWishlist: () => unknown;
	productHref: (product: ProductSummary) => string;
};

export type BlockComponentProps<T extends BlockType> = { props: BlockProps[T]; ctx: ProductLayoutContext };
