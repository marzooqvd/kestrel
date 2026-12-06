import { describe, expect, it } from 'vitest';
import { createApiClient, type Cart, type ProductSummary } from '@shop/api';
import { CartStore } from './cart.svelte';

const product = (id: string, priceCents: number, stock: number): ProductSummary => ({
	id,
	slug: id,
	name: `Product ${id}`,
	priceCents,
	currency: 'usd',
	stock,
	lowStock: false,
	imageUrl: null,
	category: { id: 'c1', name: 'Kitchen', slug: 'kitchen' },
	subcategory: null
});
const mug = product('mug', 2400, 10);
const vase = product('vase', 3900, 2);

function memoryStorage() {
	const map = new Map<string, string>();
	return {
		getItem: (key: string) => map.get(key) ?? null,
		setItem: (key: string, value: string) => void map.set(key, value),
		removeItem: (key: string) => void map.delete(key)
	};
}

type Call = { method: string; path: string; body: unknown };

/** The real API client over a fake server that records what it receives. */
function fakeServer(respond: (call: Call) => { status: number; body?: unknown }) {
	const calls: Call[] = [];
	const api = createApiClient({
		baseUrl: '/api',
		fetch: async (input, init) => {
			const call = {
				method: init?.method ?? 'GET',
				path: String(input),
				body: init?.body ? JSON.parse(String(init.body)) : undefined
			};
			calls.push(call);
			const { status, body } = respond(call);
			return new Response(body === undefined ? null : JSON.stringify(body), { status });
		}
	});
	return { api, calls };
}

const serverCart: Cart = {
	items: [{ product: mug, quantity: 5, lineTotalCents: 12000 }],
	subtotalCents: 12000,
	currency: 'usd',
	itemCount: 5
};

describe('guest cart', () => {
	it('adds, accumulates and totals lines', async () => {
		const { api, calls } = fakeServer(() => ({ status: 500 }));
		const cart = new CartStore(api, memoryStorage());

		await cart.add(mug, 2);
		await cart.add(mug, 1);
		await cart.add(vase, 1);

		expect(cart.cart.items.map((l) => [l.product.id, l.quantity])).toEqual([
			['mug', 3],
			['vase', 1]
		]);
		expect(cart.cart.subtotalCents).toBe(3 * 2400 + 3900);
		expect(cart.cart.itemCount).toBe(4);
		expect(calls).toEqual([]);
	});

	it('caps a line at stock and reports the quantity it kept', async () => {
		const cart = new CartStore(fakeServer(() => ({ status: 500 })).api, memoryStorage());
		expect(await cart.add(vase, 5)).toBe(2);
		expect(cart.quantityOf('vase')).toBe(2);
	});

	it('updates and removes lines', async () => {
		const cart = new CartStore(fakeServer(() => ({ status: 500 })).api, memoryStorage());
		await cart.add(mug, 1);
		await cart.add(vase, 1);

		await cart.setQuantity(mug, 4);
		await cart.remove(vase);

		expect(cart.cart.items.map((l) => [l.product.id, l.quantity])).toEqual([['mug', 4]]);
		expect(cart.cart.subtotalCents).toBe(4 * 2400);
	});

	it('survives a reload through storage', async () => {
		const storage = memoryStorage();
		const { api } = fakeServer(() => ({ status: 500 }));
		await new CartStore(api, storage).add(mug, 2);

		expect(new CartStore(api, storage).quantityOf('mug')).toBe(2);
	});

	it('ignores storage it cannot read', () => {
		const storage = memoryStorage();
		storage.setItem('kestrel.cart', '{not json');
		expect(new CartStore(fakeServer(() => ({ status: 500 })).api, storage).cart.items).toEqual([]);
	});
});

describe('signing in', () => {
	it('sends the guest lines to /cart/merge, shows the server cart and empties the guest cart', async () => {
		const storage = memoryStorage();
		const { api, calls } = fakeServer(() => ({ status: 200, body: serverCart }));
		const cart = new CartStore(api, storage);
		await cart.add(mug, 2);
		await cart.add(mug, 1);
		await cart.add(vase, 1);

		await cart.signedIn();

		expect(calls).toEqual([
			{
				method: 'POST',
				path: '/api/cart/merge',
				body: {
					items: [
						{ productId: 'mug', quantity: 3 },
						{ productId: 'vase', quantity: 1 }
					]
				}
			}
		]);
		expect(cart.cart).toEqual(serverCart);
		cart.signedOut();
		expect(cart.cart.items).toEqual([]);
	});

	it('loads the server cart without merging when the guest cart is empty', async () => {
		const { api, calls } = fakeServer(() => ({ status: 200, body: serverCart }));
		const cart = new CartStore(api, memoryStorage());

		await cart.signedIn();

		expect(calls.map((c) => `${c.method} ${c.path}`)).toEqual(['GET /api/cart']);
		expect(cart.cart).toEqual(serverCart);
	});

	it('keeps the guest lines when the merge fails', async () => {
		const storage = memoryStorage();
		const { api } = fakeServer(() => ({ status: 503 }));
		const cart = new CartStore(api, storage);
		await cart.add(mug, 2);

		await expect(cart.signedIn()).rejects.toThrow();

		expect(new CartStore(api, storage).quantityOf('mug')).toBe(2);
	});

	it('rolls back a server change the server refuses', async () => {
		const { api } = fakeServer((call) =>
			call.method === 'PUT'
				? { status: 409, body: { status: 409, title: 'Conflict', detail: 'Only 5 in stock', code: 5001 } }
				: { status: 200, body: serverCart }
		);
		const cart = new CartStore(api, memoryStorage());
		await cart.signedIn();

		await expect(cart.setQuantity(mug, 8)).rejects.toMatchObject({ status: 409 });

		expect(cart.cart).toEqual(serverCart);
	});
});
