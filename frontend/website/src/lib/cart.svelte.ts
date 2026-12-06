import type { ApiClient, Cart, CartMergeItem, ProductSummary } from '@shop/api';
import { STORE_CURRENCY } from './filters.ts';

/** A cart line without its derived total. The guest cart keeps these in localStorage. */
export type GuestLine = { product: ProductSummary; quantity: number };
type CartStorage = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

const STORAGE_KEY = 'kestrel.cart';

/** Narrows a ProductDetail to the summary fields, so localStorage doesn't hold layouts and descriptions. */
const summary = ({ id, slug, name, priceCents, currency, stock, lowStock, imageUrl, category, subcategory }: ProductSummary) => ({
	id,
	slug,
	name,
	priceCents,
	currency,
	stock,
	lowStock,
	imageUrl,
	category,
	subcategory
});

export function toCart(lines: GuestLine[]): Cart {
	const items = lines.map(({ product, quantity }) => ({ product, quantity, lineTotalCents: product.priceCents * quantity }));
	return {
		items,
		subtotalCents: items.reduce((sum, line) => sum + line.lineTotalCents, 0),
		currency: lines[0]?.product.currency ?? STORE_CURRENCY,
		itemCount: items.reduce((sum, line) => sum + line.quantity, 0)
	};
}

/** Sets one product's quantity, capped at its stock. 0 removes the line; a new line goes to the end. */
export function setLineQuantity(lines: GuestLine[], product: ProductSummary, quantity: number): GuestLine[] {
	const next = Math.min(Math.max(0, Math.floor(quantity)), product.stock);
	const index = lines.findIndex((line) => line.product.id === product.id);
	if (next === 0) return lines.filter((_, i) => i !== index);
	const line = { product: summary(product), quantity: next };
	return index < 0 ? [...lines, line] : lines.with(index, line);
}

export const mergePayload = (lines: GuestLine[]): CartMergeItem[] =>
	lines.map(({ product, quantity }) => ({ productId: product.id, quantity }));

function readGuestLines(storage: CartStorage): GuestLine[] {
	try {
		const raw: unknown = JSON.parse(storage.getItem(STORAGE_KEY) ?? '[]');
		// localStorage is outside our control, so drop anything that doesn't look like a line.
		return Array.isArray(raw)
			? raw.filter((l) => typeof l?.product?.id === 'string' && Number.isInteger(l.quantity) && l.quantity > 0)
			: [];
	} catch {
		return [];
	}
}

function writeGuestLines(storage: CartStorage, lines: GuestLine[]) {
	if (lines.length) storage.setItem(STORAGE_KEY, JSON.stringify(lines));
	else storage.removeItem(STORAGE_KEY);
}

/**
 * The one cart the UI reads. Guests keep it in localStorage; signed-in shoppers use the server cart.
 * Changes show at once and roll back if the server refuses them.
 */
export class CartStore {
	cart: Cart = $state(toCart([]));
	/** True while the server cart loads or a guest cart merges after sign-in. */
	syncing = $state(false);
	#signedIn = false;
	#api: ApiClient;
	#storage: CartStorage;

	constructor(api: ApiClient, storage: CartStorage) {
		this.#api = api;
		this.#storage = storage;
		this.cart = toCart(readGuestLines(storage));
	}

	quantityOf(productId: string): number {
		return this.cart.items.find((line) => line.product.id === productId)?.quantity ?? 0;
	}

	/** Resolves to the quantity now in the cart, which is lower than asked for when stock runs out. */
	async add(product: ProductSummary, quantity: number): Promise<number> {
		await this.setQuantity(product, this.quantityOf(product.id) + quantity);
		return this.quantityOf(product.id);
	}

	/** 0 removes the line. Rejects with the server's ApiError (such as 409 over stock) after rolling back. */
	async setQuantity(product: ProductSummary, quantity: number): Promise<void> {
		const previous = this.cart;
		const current = previous.items.map(({ product, quantity }) => ({ product, quantity }));
		const lines = setLineQuantity(current, product, quantity);
		this.cart = toCart(lines);
		if (!this.#signedIn) return writeGuestLines(this.#storage, lines);
		try {
			this.cart = await this.#api.cart.setQuantity(product.id, quantity);
		} catch (error) {
			this.cart = previous;
			throw error;
		}
	}

	remove(product: ProductSummary): Promise<void> {
		return this.setQuantity(product, 0);
	}

	/** Call once a shopper signs in: sends the guest cart to the server, then shows the server cart. */
	async signedIn(): Promise<void> {
		this.#signedIn = true;
		this.syncing = true;
		try {
			const lines = readGuestLines(this.#storage);
			this.cart = lines.length ? await this.#api.cart.merge(mergePayload(lines)) : await this.#api.cart.get();
			// Only after the server has the lines, so a failed merge loses nothing.
			writeGuestLines(this.#storage, []);
		} finally {
			this.syncing = false;
		}
	}

	signedOut(): void {
		this.#signedIn = false;
		this.cart = toCart(readGuestLines(this.#storage));
	}

	async refresh(): Promise<void> {
		if (this.#signedIn) this.cart = await this.#api.cart.get();
	}
}
