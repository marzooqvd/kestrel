// A stand-in for the Spring Boot API, built from the shapes in docs/contract.md, for the screenshot script.
// It lives in scripts/, outside the app bundle. Images are the design system's sample SVGs.

const img = (name) => `/fixture-images/${name}.svg`;
const now = Date.parse('2026-12-01T10:00:00Z');
const daysAgo = (n) => new Date(now - n * 86_400_000).toISOString();

const ref = (id, name, slug) => ({ id, name, slug });
const kitchen = ref('c-kitchen', 'Kitchen', 'kitchen');
const dining = ref('c-dining', 'Dining', 'dining');
const home = ref('c-home', 'Home', 'home');
const gifts = ref('c-gifts', 'Gifts', 'gifts');
const cookware = ref('c-cookware', 'Cookware', 'cookware');
const utensils = ref('c-utensils', 'Utensils', 'utensils');
const serveware = ref('c-serveware', 'Serveware', 'serveware');
const drinkware = ref('c-drinkware', 'Drinkware', 'drinkware');
const vases = ref('c-vases', 'Vases', 'vases');
const candles = ref('c-candles', 'Candles', 'candles');

// [name, price in cents, stock, image, category, subcategory]
const rows = [
	['Hearth Stoneware Pitcher', 6800, 4, 'pitcher-terracotta', dining, serveware],
	['Ink Glazed Mug', 2400, 32, 'mug-ink', dining, drinkware],
	['Oat Serving Bowl', 5200, 0, 'bowl-oat', dining, serveware],
	['Walnut Serving Tray', 7400, 18, 'tray-walnut', kitchen, utensils],
	['Ember Bud Vase', 3900, 12, 'vase-rust', home, vases],
	['Amber Hearth Candle', 2800, 3, 'candle-amber', home, candles],
	['Sand Pitcher', 6400, 9, 'pitcher-sand', dining, serveware],
	['Moss Pitcher', 6400, 14, 'pitcher-moss', dining, serveware],
	['Walnut Spoon Rest', 1800, 40, 'tray-walnut', kitchen, utensils],
	['Oat Mixing Bowl', 4600, 7, 'bowl-oat', kitchen, cookware],
	['Ink Espresso Cup', 1900, 25, 'mug-ink', dining, drinkware],
	['Rust Stem Vase', 4800, 2, 'vase-rust', home, vases],
	['Amber Taper Set', 2200, 30, 'candle-amber', home, candles],
	['Terracotta Baker', 8800, 6, 'pitcher-terracotta', kitchen, cookware],
	['Gift Card', 5000, 999, 'candle-amber', gifts, null]
];

const slugify = (s) => s.toLowerCase().replaceAll(' ', '-');
export const products = rows.map(([name, priceCents, stock, image, category, subcategory], i) => ({
	id: `p-${i + 1}`,
	slug: slugify(name),
	name,
	priceCents,
	currency: 'usd',
	stock,
	lowStock: stock > 0 && stock <= 5,
	imageUrl: img(image),
	category,
	subcategory,
	createdAt: daysAgo(i)
}));
const summary = ({ createdAt, ...p }) => p;

const count = (pred) => products.filter(pred).length;
const cat = (c, children, image, description) => ({
	...c,
	description,
	imageUrl: image && img(image),
	position: 0,
	parentId: null,
	productCount: count((p) => p.category.id === c.id),
	children: children.map((s) => ({
		...s,
		description: null,
		imageUrl: null,
		position: 0,
		parentId: c.id,
		productCount: count((p) => p.subcategory?.id === s.id),
		children: []
	}))
});
export const categories = [
	cat(kitchen, [cookware, utensils], 'tray-walnut', 'Tools and bakeware that earn their place on the counter.'),
	cat(dining, [serveware, drinkware], 'pitcher-terracotta', 'Stoneware for the table, thrown by hand.'),
	cat(home, [vases, candles], 'vase-rust', 'Small things that make a room feel lived in.'),
	cat(gifts, [], null, null) // no image: the home page draws a name tile instead
];

const layout = {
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
		{ id: 'b8', type: 'related', width: 'full', props: { title: 'Pairs well with', limit: 4 } }
	]
};

function detail(p) {
	const images = [p.imageUrl, img('pitcher-sand'), img('pitcher-moss')];
	return {
		...summary(p),
		description:
			'Thrown by hand in a small studio outside Porto. The outside is left raw and warm to the touch; the inside is glazed so it cleans up in seconds.\n\nEvery piece is slightly different.',
		images,
		attributes: { Material: 'Stoneware, food-safe glaze', Capacity: '1 L / 34 fl oz', Care: 'Dishwasher safe', Origin: 'Portugal' },
		layout
	};
}

export const user = {
	id: 'u-1',
	firstName: 'Ada',
	lastName: 'Lovelace',
	email: 'customer@shop.test',
	role: 'CUSTOMER',
	avatarUrl: null,
	active: true,
	createdAt: daysAgo(90)
};

const line = (p, quantity) => ({ product: summary(p), quantity, lineTotalCents: p.priceCents * quantity });
const cartOf = (items) => ({
	items,
	subtotalCents: items.reduce((s, l) => s + l.lineTotalCents, 0),
	currency: 'usd',
	itemCount: items.reduce((s, l) => s + l.quantity, 0)
});
const serverCart = cartOf([line(products[0], 1), line(products[1], 2)]);

const address = { name: 'Ada Lovelace', line1: '12 St James’s Square', line2: null, city: 'London', state: null, postalCode: 'SW1Y 4JH', country: 'GB' };
const refundableStatuses = ['PAID', 'SHIPPED', 'DELIVERED', 'PARTIALLY_REFUNDED'];
const manualMoves = { PENDING_PAYMENT: ['CANCELLED'], PAID: ['SHIPPED'], SHIPPED: ['DELIVERED'] };
const order = (number, status, days, items, extra = {}) => {
	const subtotalCents = items.reduce((s, i) => s + i.unitPriceCents * i.quantity, 0);
	const o = {
		id: `o-${number}`,
		number,
		status,
		totalCents: subtotalCents,
		currency: 'usd',
		itemCount: items.reduce((s, i) => s + i.quantity, 0),
		customerEmail: user.email,
		createdAt: daysAgo(days),
		items,
		subtotalCents,
		refundedCents: 0,
		shippingAddress: status === 'PENDING_PAYMENT' || status === 'CANCELLED' ? null : address,
		paidAt: status === 'PENDING_PAYMENT' || status === 'CANCELLED' ? null : daysAgo(days),
		refunds: [],
		customer: { id: user.id, email: user.email, firstName: user.firstName, lastName: user.lastName },
		...extra
	};
	return {
		...o,
		refundableCents: refundableStatuses.includes(status) ? o.totalCents - o.refundedCents : 0,
		allowedTransitions: manualMoves[status] ?? []
	};
};
const item = (p, quantity) => ({ productId: p.id, productName: p.name, imageUrl: p.imageUrl, unitPriceCents: p.priceCents, quantity });
export const orders = [
	order(1042, 'SHIPPED', 2, [item(products[0], 1), item(products[4], 2)]),
	order(1037, 'PARTIALLY_REFUNDED', 12, [item(products[3], 1), item(products[1], 2)], {
		refundedCents: 2400,
		refunds: [{ id: 'r-1', amountCents: 2400, status: 'SUCCEEDED', reason: 'Chipped mug', createdAt: daysAgo(10) }]
	}),
	order(1021, 'DELIVERED', 30, [item(products[5], 3)]),
	order(1009, 'CANCELLED', 45, [item(products[6], 1)])
];

const page = (content, pageNo, size, total) => ({
	content,
	page: pageNo,
	size,
	totalElements: total,
	totalPages: Math.max(1, Math.ceil(total / size))
});

const sorts = {
	newest: (a, b) => b.createdAt.localeCompare(a.createdAt),
	price_asc: (a, b) => a.priceCents - b.priceCents,
	price_desc: (a, b) => b.priceCents - a.priceCents,
	name_asc: (a, b) => a.name.localeCompare(b.name)
};

function listProducts(q) {
	const num = (k) => (q.has(k) ? Number(q.get(k)) : null);
	const [min, max] = [num('minPrice'), num('maxPrice')];
	const text = q.get('q')?.toLowerCase();
	const found = products
		.filter((p) => !q.get('category') || p.category.slug === q.get('category'))
		.filter((p) => !q.get('subcategory') || p.subcategory?.slug === q.get('subcategory'))
		.filter((p) => !text || p.name.toLowerCase().includes(text))
		.filter((p) => min === null || p.priceCents >= min)
		.filter((p) => max === null || p.priceCents <= max)
		.filter((p) => q.get('inStock') !== 'true' || p.stock > 0)
		.sort(sorts[q.get('sort') ?? 'newest']);
	const size = Number(q.get('size') ?? 24);
	const pageNo = Number(q.get('page') ?? 0);
	return page(found.slice(pageNo * size, pageNo * size + size).map(summary), pageNo, size, found.length);
}

const problem = (status, title, detail) => ({ status, body: { status, title, detail, code: 0, timestamp: new Date(now).toISOString() } });

/** Answers one API call. `signedIn` decides what /auth/refresh says, which is what restores a session. */
export function respond(method, path, query, { signedIn }) {
	const auth = { accessToken: 'fixture-token', expiresIn: 900, user };
	const routes = [
		['GET', /^\/categories$/, () => categories],
		['GET', /^\/products$/, () => listProducts(query)],
		['GET', /^\/products\/([^/]+)\/related$/, (slug) => products.filter((p) => p.slug !== slug).slice(0, Number(query.get('limit') ?? 4)).map(summary)],
		['GET', /^\/products\/([^/]+)$/, (slug) => {
			const p = products.find((x) => x.slug === slug);
			return p ? detail(p) : problem(404, 'Not Found', 'Product not found');
		}],
		['POST', /^\/auth\/refresh$/, () => (signedIn ? auth : problem(401, 'Unauthorized', 'No session'))],
		['POST', /^\/auth\/(login|register)$/, () => auth],
		['POST', /^\/auth\/logout$/, () => null],
		['GET', /^\/cart$/, () => serverCart],
		['POST', /^\/cart\/merge$/, () => serverCart],
		['GET', /^\/wishlist$/, () => [summary(products[4]), summary(products[7])]],
		['GET', /^\/orders$/, () => page(orders.map(({ items, subtotalCents, refundedCents, shippingAddress, paidAt, refunds, customer, refundableCents, allowedTransitions, ...s }) => s), 0, 10, orders.length)],
		['GET', /^\/orders\/([^/]+)$/, (id) => orders.find((o) => o.id === id) ?? problem(404, 'Not Found', 'Order not found')],
		['GET', /^\/me\/cards$/, () => [
			{ id: 'pm-1', brand: 'visa', last4: '4242', expMonth: 4, expYear: 2029 },
			{ id: 'pm-2', brand: 'mastercard', last4: '4444', expMonth: 11, expYear: 2027 }
		]],
		['GET', /^\/me\/data-requests$/, () => [
			{ id: 'd-1', type: 'EXPORT', status: 'COMPLETED', downloadUrl: 'https://example.com/export.json', createdAt: new Date(Date.now() - 3600_000).toISOString(), completedAt: new Date(Date.now() - 3000_000).toISOString() }
		]],
		['GET', /^\/me$/, () => user]
	];
	for (const [m, pattern, handler] of routes) {
		const match = method === m && pattern.exec(path);
		if (!match) continue;
		const result = handler(...match.slice(1));
		if (result && typeof result.status === 'number' && result.body) return result;
		return { status: result === null ? 204 : 200, body: result };
	}
	return problem(404, 'Not Found', `No fixture for ${method} ${path}`);
}
