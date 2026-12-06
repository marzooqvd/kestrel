import { STORE_CURRENCY, type ApiClient, type Cart, type CartMergeItem, type ProductSummary } from '@shop/api';

export type GuestLine = { product: ProductSummary; quantity: number };
type CartStorage = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

const STORAGE_KEY = 'kestrel.cart';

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
		currency: STORE_CURRENCY,
		itemCount: items.reduce((sum, line) => sum + line.quantity, 0)
	};
}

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

export class CartStore {
	cart: Cart = $state(toCart([]));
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

	async add(product: ProductSummary, quantity: number): Promise<number> {
		await this.setQuantity(product, this.quantityOf(product.id) + quantity);
		return this.quantityOf(product.id);
	}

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

	async signedIn(): Promise<void> {
		this.#signedIn = true;
		this.syncing = true;
		try {
			const lines = readGuestLines(this.#storage);
			this.cart = lines.length ? await this.#api.cart.merge(mergePayload(lines)) : await this.#api.cart.get();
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
