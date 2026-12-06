// A stand-in for the Spring Boot API, built from the shapes in docs/contract.md. The screenshot script
// serves it through Playwright's page.route, so it never ships in the app.
import { readFileSync } from 'node:fs';

const samples = new URL('../../design-system/static/samples/', import.meta.url).pathname;
const img = (name) => `http://localhost:4567/shop-media/public/products/${name}.svg`;
const day = (n) => new Date(Date.UTC(2026, 11, 6 - n, 9 + (n % 8), (n * 17) % 60)).toISOString();

const ref = (c) => ({ id: c.id, name: c.name, slug: c.slug });
const cat = (id, name, position, parentId = null, productCount = 0, children = []) => ({
	id,
	name,
	slug: name.toLowerCase().replaceAll(' ', '-'),
	description: null,
	imageUrl: null,
	position,
	parentId,
	productCount,
	children
});
const serveware = cat('c-serveware', 'Serveware', 0, 'c-kitchen', 6);
const cookware = cat('c-cookware', 'Cookware', 1, 'c-kitchen', 2);
const lighting = cat('c-lighting', 'Lighting', 0, 'c-home', 2);
const decor = cat('c-decor', 'Decor', 1, 'c-home', 2);
const linens = cat('c-linens', 'Linens', 0, 'c-table', 2);
const kitchen = cat('c-kitchen', 'Kitchen', 0, null, 8, [serveware, cookware]);
const home = cat('c-home', 'Home', 1, null, 4, [lighting, decor]);
const table = cat('c-table', 'Table', 2, null, 2, [linens]);
const gifts = cat('c-gifts', 'Gift cards', 3, null, 0);
kitchen.description = 'Pieces for cooking and serving, thrown and turned by small studios.';
kitchen.imageUrl = img('pitcher-terracotta');
home.imageUrl = img('vase-rust');
serveware.imageUrl = img('bowl-oat');
lighting.imageUrl = img('candle-amber');
const categories = [kitchen, home, table, gifts];
const parentOf = { 'c-serveware': kitchen, 'c-cookware': kitchen, 'c-lighting': home, 'c-decor': home, 'c-linens': table };

export const globalLayout = {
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
		{ id: 'b7', type: 'related', width: 'full', props: { title: 'Pairs well with', limit: 4 } }
	]
};

let seq = 0;
function product(name, priceCents, stock, sub, images, extra = {}) {
	seq += 1;
	const parent = parentOf[sub.id];
	return {
		id: `p-${seq}`,
		slug: name.toLowerCase().replaceAll(' ', '-'),
		name,
		priceCents,
		currency: 'usd',
		stock,
		lowStock: stock > 0 && stock <= 5,
		imageUrl: images[0] ? img(images[0]) : null,
		category: ref(parent),
		subcategory: ref(sub),
		description:
			'Thrown by hand in a small studio outside Porto, it holds a full litre and pours without a drip.\n\nThe outside is left raw and warm to the touch; the inside is glazed so it cleans up in seconds.',
		images: images.map(img),
		attributes: { Material: 'Stoneware, food-safe glaze', Capacity: '1 L / 34 fl oz', Care: 'Dishwasher safe', Origin: 'Made in Portugal' },
		layout: globalLayout,
		categoryId: sub.id,
		active: true,
		layoutOverride: null,
		createdAt: day(seq * 3),
		updatedAt: day(seq),
		...extra
	};
}

const products = [
	product('Hearth Stoneware Pitcher', 6800, 4, serveware, ['pitcher-terracotta', 'pitcher-sand', 'pitcher-moss']),
	product('Ink Glazed Mug', 2400, 32, serveware, ['mug-ink']),
	product('Oat Serving Bowl', 5200, 0, serveware, ['bowl-oat']),
	product('Ember Bud Vase', 3900, 12, decor, ['vase-rust']),
	product('Amber Hearth Candle', 2800, 3, lighting, ['candle-amber']),
	product('Walnut Serving Tray', 7400, 18, serveware, ['tray-walnut']),
	product('Sand Pitcher', 6400, 2, serveware, ['pitcher-sand'], { active: false }),
	product('Moss Pitcher', 6400, 9, serveware, ['pitcher-moss']),
	product('Stonewashed Linen Napkins', 3200, 40, linens, []),
	product('Cast Iron Skillet', 8900, 5, cookware, []),
	product('Beeswax Taper Pair', 1800, 64, lighting, ['candle-amber']),
	product('Linen Table Runner', 4600, 0, linens, [], { active: false }),
	product('Terracotta Oil Cruet', 3400, 21, serveware, ['pitcher-terracotta']),
	product('Rust Glaze Vase', 5800, 7, decor, ['vase-rust'])
];
products[7].layoutOverride = {
	blocks: [
		{ id: 'm1', type: 'gallery', width: 'full', props: { style: 'grid' } },
		{ id: 'm2', type: 'buyBox', width: 'half', props: { showStock: true, showWishlist: false } },
		{ id: 'm3', type: 'specs', width: 'half', props: {} }
	]
};
products[7].layout = products[7].layoutOverride;

const users = [
	user('u-admin', 'Maya', 'Okafor', 'admin@shop.test', 'ADMIN', 400),
	user('u-manager', 'Theo', 'Lindqvist', 'manager@shop.test', 'MANAGER', 320),
	user('u-customer', 'Casey', 'Morgan', 'customer@shop.test', 'CUSTOMER', 300),
	user('u-4', 'Priya', 'Raman', 'priya.raman@example.com', 'CUSTOMER', 120),
	user('u-5', 'Jonas', 'Weber', 'jonas.weber@example.com', 'CUSTOMER', 90),
	user('u-6', 'Lucía', 'Fernández', 'lucia.f@example.com', 'CUSTOMER', 41),
	user('u-7', 'Sam', 'Carter', 'sam.carter@example.com', 'CUSTOMER', 30, false),
	user('u-8', 'Noor', 'Haddad', 'noor@shop.test', 'MANAGER', 12)
];
function user(id, firstName, lastName, email, role, age, active = true) {
	return { id, firstName, lastName, email, role, avatarUrl: null, active, createdAt: day(age) };
}
const passwords = { 'admin@shop.test': 'Admin123!', 'manager@shop.test': 'Manager123!', 'customer@shop.test': 'Customer123!' };

const statuses = ['PAID', 'SHIPPED', 'DELIVERED', 'PENDING_PAYMENT', 'DELIVERED', 'PARTIALLY_REFUNDED', 'SHIPPED', 'CANCELLED', 'DELIVERED', 'REFUNDED', 'PAID', 'DELIVERED'];
const emails = users.filter((u) => u.role === 'CUSTOMER').map((u) => u.email);
const orders = statuses.map((status, i) => ({
	id: `o-${1042 - i}`,
	number: 1042 - i,
	status,
	totalCents: [11600, 9800, 6800, 4800, 15600, 11600, 2400, 7400, 13200, 3900, 8900, 5200][i],
	currency: 'usd',
	itemCount: [3, 2, 1, 2, 3, 3, 1, 1, 4, 1, 1, 1][i],
	customerEmail: emails[i % emails.length],
	createdAt: day(i)
}));

const address = { name: 'Priya Raman', line1: '18 Rua das Flores', line2: 'Apt 3B', city: 'Porto', state: null, postalCode: '4050-262', country: 'PT' };
function detail(summary, items, refunds = []) {
	const customer = users.find((u) => u.email === summary.customerEmail);
	return {
		...summary,
		items,
		subtotalCents: items.reduce((s, it) => s + it.unitPriceCents * it.quantity, 0),
		refundedCents: refunds.filter((r) => r.status === 'SUCCEEDED').reduce((s, r) => s + r.amountCents, 0),
		shippingAddress: { ...address, name: `${customer.firstName} ${customer.lastName}` },
		paidAt: summary.status === 'PENDING_PAYMENT' ? null : summary.createdAt,
		refunds,
		customer: { id: customer.id, email: customer.email, firstName: customer.firstName, lastName: customer.lastName }
	};
}
const refundableStatuses = ['PAID', 'SHIPPED', 'DELIVERED', 'PARTIALLY_REFUNDED'];
const manualMoves = { PENDING_PAYMENT: ['CANCELLED'], PAID: ['SHIPPED'], SHIPPED: ['DELIVERED'] };
const withRules = (o) => ({
	...o,
	refundableCents: refundableStatuses.includes(o.status)
		? o.totalCents - o.refundedCents - o.refunds.filter((r) => r.status === 'PENDING').reduce((s, r) => s + r.amountCents, 0)
		: 0,
	allowedTransitions: manualMoves[o.status] ?? []
});
const line = (p, quantity) => ({ productId: p.id, productName: p.name, imageUrl: p.imageUrl, unitPriceCents: p.priceCents, quantity });
const details = Object.fromEntries(
	orders.map((o, i) => {
		const items = i % 2 ? [line(products[1], 2), line(products[3], 1)] : [line(products[0], 1), line(products[1], 2)];
		const refunds =
			o.status === 'PARTIALLY_REFUNDED'
				? [{ id: 'r-1', amountCents: 2400, status: 'SUCCEEDED', reason: 'One mug arrived chipped', createdAt: day(1) }]
				: o.status === 'REFUNDED'
					? [{ id: 'r-2', amountCents: o.totalCents, status: 'SUCCEEDED', reason: 'Order arrived late', createdAt: day(4) }]
					: [];
		const d = detail(o, items, refunds);
		return [o.id, { ...d, totalCents: d.subtotalCents }];
	})
);
for (const o of orders) o.totalCents = details[o.id].totalCents;

const revenueByDay = Array.from({ length: 30 }, (_, i) => {
	const n = 29 - i;
	const date = day(n).slice(0, 10);
	const weekend = [0, 6].includes(new Date(date).getUTCDay());
	const revenueCents = Math.round((42000 + 26000 * Math.sin(i / 3.2) + i * 1400 + (weekend ? 21000 : 0)) / 100) * 100;
	return { date, revenueCents: Math.max(revenueCents, 8000) };
});

const problem = (status, title, detail, code, errors) => ({ status, title, detail, code, timestamp: new Date().toISOString(), errors });
const page = (items, query, defaultSize = 20) => {
	const size = Number(query.get('size') ?? defaultSize);
	const p = Number(query.get('page') ?? 0);
	return { content: items.slice(p * size, (p + 1) * size), page: p, size, totalElements: items.length, totalPages: Math.max(1, Math.ceil(items.length / size)) };
};

/** One fixture API per browser context. `slowPolls` is how many order reads a refund stays PENDING for. */
export function createFixtureApi({ slowPolls = 2 } = {}) {
	let signedIn = null;
	let layout = structuredClone(globalLayout);
	const state = { products: structuredClone(products), users: structuredClone(users), details: structuredClone(details) };
	const pending = new Map();

	return async function handle(route) {
		const request = route.request();
		const url = new URL(request.url());
		const path = url.pathname.replace(/^\/admin-api/, '');
		const method = request.method();
		const body = request.headers()['content-type']?.includes('json') ? request.postDataJSON() : undefined;
		const json = (data, status = 200) => route.fulfill({ status, contentType: 'application/json', body: JSON.stringify(data) });
		const auth = (user) => json({ accessToken: `token-${user.id}`, expiresIn: 900, user });
		const q = url.searchParams;
		let m;

		if (path === '/auth/refresh') return signedIn ? auth(signedIn) : json(problem(401, 'Unauthorized', 'No session', 2001), 401);
		if (path === '/auth/login') {
			const found = state.users.find((u) => u.email === body.email);
			if (!found || passwords[found.email] !== body.password) return json(problem(401, 'Unauthorized', 'Bad credentials', 2002), 401);
			signedIn = found;
			return auth(found);
		}
		if (path === '/auth/logout') {
			signedIn = null;
			return route.fulfill({ status: 204 });
		}
		if (!signedIn) return json(problem(401, 'Unauthorized', 'Sign in first', 2001), 401);

		if (path === '/admin/stats') {
			return json({
				revenueCents: revenueByDay.reduce((s, d) => s + d.revenueCents, 0),
				ordersCount: 312,
				paidOrdersCount: 287,
				customersCount: 1204,
				revenueByDay,
				recentOrders: orders.slice(0, 8),
				lowStock: state.products.filter((p) => p.stock <= 5 && p.active)
			});
		}
		if (path === '/admin/products' && method === 'GET') {
			const term = (q.get('q') ?? '').toLowerCase();
			const category = q.get('category');
			const active = q.get('active');
			const list = state.products.filter(
				(p) =>
					(!term || p.name.toLowerCase().includes(term)) &&
					(!category || p.categoryId === category || p.category.id === category) &&
					(active === null || String(p.active) === active)
			);
			return json(page(list, q));
		}
		if ((m = path.match(/^\/admin\/products\/([^/]+)$/))) {
			const index = state.products.findIndex((p) => p.id === m[1]);
			if (index < 0) return json(problem(404, 'Not Found', 'No such product', 4001), 404);
			if (method === 'GET') return json(state.products[index]);
			if (method === 'DELETE') {
				state.products.splice(index, 1);
				return route.fulfill({ status: 204 });
			}
			if (method === 'PUT') {
				const next = { ...state.products[index], ...body, updatedAt: new Date().toISOString() };
				next.layout = body.layoutOverride ?? layout;
				next.lowStock = next.stock > 0 && next.stock <= 5;
				state.products[index] = next;
				return json(next);
			}
		}
		if (path === '/admin/uploads') return json({ url: img('vase-rust') }, 201);
		if (path === '/admin/categories' && method === 'POST') return json({ ...cat(`c-${Date.now()}`, body.name, body.position, body.parentId), ...body }, 201);
		if (path === '/admin/categories' || path === '/categories') return json(categories);
		if ((m = path.match(/^\/admin\/categories\/([^/]+)$/))) {
			const found = categories.flatMap((c) => [c, ...c.children]).find((c) => c.id === m[1]);
			if (method === 'PUT') return json({ ...found, ...body });
			if (method === 'DELETE') {
				if (found.children.length || found.productCount)
					return json(problem(409, 'Conflict', `“${found.name}” still has ${found.children.length ? 'subcategories' : 'products'}. Move or delete them first.`, 4004), 409);
				return route.fulfill({ status: 204 });
			}
		}
		if (path === '/admin/settings/product-layout') {
			if (method === 'PUT') layout = body;
			return json(layout);
		}
		if ((m = path.match(/^\/products\/([^/]+)\/related$/))) {
			return json(state.products.filter((p) => p.slug !== m[1] && p.active).slice(0, Number(q.get('limit') ?? 4)));
		}
		if (path === '/admin/orders') {
			const status = q.get('status');
			const term = (q.get('q') ?? '').toLowerCase();
			const list = orders.filter(
				(o) => (!status || o.status === status) && (!term || String(o.number).includes(term) || o.customerEmail.includes(term))
			);
			return json(page(list, q));
		}
		if ((m = path.match(/^\/admin\/orders\/([^/]+)(\/status|\/refunds)?$/))) {
			const order = state.details[m[1]];
			if (!order) return json(problem(404, 'Not Found', 'No such order', 6001), 404);
			if (m[2] === '/status') {
				order.status = body.status;
				return json(withRules(order));
			}
			if (m[2] === '/refunds') {
				const refund = { id: `r-${Date.now()}`, amountCents: body.amountCents, status: 'PENDING', reason: body.reason, createdAt: new Date().toISOString() };
				order.refunds = [refund, ...order.refunds];
				pending.set(refund.id, slowPolls);
				return json(refund, 201);
			}
			for (const refund of order.refunds) {
				if (refund.status !== 'PENDING') continue;
				const left = pending.get(refund.id) ?? 0;
				if (left > 0) pending.set(refund.id, left - 1);
				else {
					refund.status = 'SUCCEEDED';
					order.refundedCents += refund.amountCents;
					order.status = order.refundedCents >= order.totalCents ? 'REFUNDED' : 'PARTIALLY_REFUNDED';
				}
			}
			return json(withRules(order));
		}
		if (path === '/admin/users' && method === 'GET') {
			const term = (q.get('q') ?? '').toLowerCase();
			const role = q.get('role');
			const list = state.users.filter(
				(u) => (!role || u.role === role) && (!term || `${u.firstName} ${u.lastName} ${u.email}`.toLowerCase().includes(term))
			);
			return json(page(list, q));
		}
		if (path === '/admin/users' && method === 'POST') {
			const created = user(`u-${Date.now()}`, body.firstName, body.lastName, body.email, body.role, 0);
			state.users.unshift(created);
			return json(created, 201);
		}
		if ((m = path.match(/^\/admin\/users\/([^/]+)$/)) && method === 'PATCH') {
			const target = state.users.find((u) => u.id === m[1]);
			Object.assign(target, body);
			return json(target);
		}
		return json(problem(404, 'Not Found', `No fixture for ${method} ${path}`, 1000), 404);
	};
}

/** Serves product images from the design system's samples, standing in for LocalStack S3. */
export function serveSample(route) {
	const name = new URL(route.request().url()).pathname.split('/').pop();
	try {
		return route.fulfill({ contentType: 'image/svg+xml', body: readFileSync(samples + name) });
	} catch {
		return route.fulfill({ status: 404 });
	}
}
