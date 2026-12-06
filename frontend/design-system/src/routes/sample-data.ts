import type { ProductDetail, ProductSummary } from '@shop/api';

const kitchen = { id: 'c-kitchen', name: 'Kitchen', slug: 'kitchen' };
const serveware = { id: 'c-serveware', name: 'Serveware', slug: 'serveware' };
const home = { id: 'c-home', name: 'Home', slug: 'home' };
const img = (name: string) => `/samples/${name}.svg`;

export const sampleProduct: ProductDetail = {
	id: 'p-hearth',
	slug: 'hearth-stoneware-pitcher',
	name: 'Hearth Stoneware Pitcher',
	priceCents: 6800,
	currency: 'usd',
	stock: 4,
	lowStock: true,
	imageUrl: img('pitcher-terracotta'),
	category: kitchen,
	subcategory: serveware,
	description:
		'Thrown by hand in a small studio outside Porto, the Hearth pitcher holds a full litre and pours without a drip.\n\nThe outside is left raw and warm to the touch; the inside is glazed so it cleans up in seconds. Every piece is slightly different.',
	images: [img('pitcher-terracotta'), img('pitcher-sand'), img('pitcher-moss')],
	attributes: {
		Material: 'Stoneware, food-safe glaze',
		Capacity: '1 L / 34 fl oz',
		Dimensions: '14 × 11 × 21 cm',
		Care: 'Dishwasher safe',
		Origin: 'Made in Portugal'
	},
	layout: {
		blocks: [
			{ id: 'b1', type: 'banner', width: 'full', props: { text: 'Free shipping on orders over $75', tone: 'accent' } },
			{ id: 'b2', type: 'gallery', width: 'half', props: { style: 'carousel' } },
			{ id: 'b3', type: 'buyBox', width: 'half', props: { showStock: true, showWishlist: true } },
			{
				id: 'b4',
				type: 'trustBadges',
				width: 'full',
				props: { items: ['Free shipping over $75', '30-day returns', '2-year warranty', 'Secure checkout'] }
			},
			{ id: 'b5', type: 'description', width: 'half', props: {} },
			{ id: 'b6', type: 'specs', width: 'half', props: { title: 'Details' } },
			{
				id: 'b7',
				type: 'richText',
				width: 'full',
				props: {
					title: 'From the studio',
					body: 'Each pitcher spends two days drying before its first firing.\nWe sign the base of every piece.'
				}
			},
			{ id: 'b8', type: 'related', width: 'full', props: { title: 'Pairs well with', limit: 4 } }
		]
	}
};

const summary = (name: string, priceCents: number, stock: number, image: string, inServeware: boolean): ProductSummary => ({
	id: `p-${image}`,
	slug: name.toLowerCase().replaceAll(' ', '-'),
	name,
	priceCents,
	currency: 'usd',
	stock,
	lowStock: stock > 0 && stock <= 5,
	imageUrl: img(image),
	category: inServeware ? kitchen : home,
	subcategory: inServeware ? serveware : null
});

export const sampleRelated: ProductSummary[] = [
	summary('Ink Glazed Mug', 2400, 32, 'mug-ink', true),
	summary('Oat Serving Bowl', 5200, 0, 'bowl-oat', true),
	summary('Ember Bud Vase', 3900, 12, 'vase-rust', false),
	summary('Amber Hearth Candle', 2800, 3, 'candle-amber', false),
	summary('Walnut Serving Tray', 7400, 18, 'tray-walnut', true)
];
