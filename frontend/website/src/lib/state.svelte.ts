import { goto } from '$app/navigation';
import { toast } from '@shop/ui';
import type { ProductSummary, User } from '@shop/api';
import { api, errorMessage } from './api';
import { CartStore } from './cart.svelte';
import { loginHref } from './redirect';

export { api };

export const session = $state({ user: null as User | null });
export const ui = $state({ cartOpen: false });

// globalThis, so importing this module outside a browser (the build reads +layout.ts) doesn't throw.
export const cart = new CartStore(api, globalThis.localStorage);

export const wishlist = new (class {
	items: ProductSummary[] = $state([]);
	ids = $derived(new Set(this.items.map((p) => p.id)));

	async load() {
		this.items = await api.wishlist.list();
	}

	/** Optimistic: the heart fills at once and empties again if the server refuses. */
	async toggle(product: ProductSummary) {
		const previous = this.items;
		const saved = this.ids.has(product.id);
		this.items = saved ? previous.filter((p) => p.id !== product.id) : [product, ...previous];
		try {
			await (saved ? api.wishlist.remove(product.id) : api.wishlist.add(product.id));
		} catch (error) {
			this.items = previous;
			throw error;
		}
	}
})();

// Every sign-in (login, register, session restore) merges the guest cart; sign-out returns to it.
api.onAuthChange((user) => {
	const previous = session.user;
	session.user = user;
	if (user && user.id !== previous?.id) {
		cart.signedIn().catch((e) => toast.error('Could not load your cart', errorMessage(e)));
		wishlist.load().catch(() => {});
	} else if (!user && previous) {
		cart.signedOut();
		wishlist.items = [];
	}
});

export const isStaff = (user: User | null) => user?.role === 'ADMIN' || user?.role === 'MANAGER';

export async function addToCart(product: ProductSummary, quantity: number) {
	try {
		const before = cart.quantityOf(product.id);
		const now = await cart.add(product, quantity);
		if (now < before + quantity) toast.warning(`Only ${product.stock} in stock`, 'Your cart has every one we have.');
		ui.cartOpen = true;
	} catch (error) {
		toast.error('Could not add to cart', errorMessage(error));
	}
}

export async function setCartQuantity(product: ProductSummary, quantity: number) {
	try {
		await cart.setQuantity(product, quantity);
	} catch (error) {
		toast.error('Could not update your cart', errorMessage(error));
	}
}

/** Guests go to sign in first and come back to `returnTo`. */
export async function toggleWishlist(product: ProductSummary, returnTo: string) {
	if (!session.user) return goto(loginHref(returnTo));
	const saving = !wishlist.ids.has(product.id);
	try {
		await wishlist.toggle(product);
		toast.success(saving ? 'Saved to your wishlist' : 'Removed from your wishlist', product.name);
	} catch (error) {
		toast.error('Could not update your wishlist', errorMessage(error));
	}
}

/** Creates the order and leaves for Stripe Checkout. Resolves only on failure, so a spinner can stay up. */
export async function checkout() {
	if (!session.user) return goto(loginHref('/cart'));
	try {
		const { checkoutUrl } = await api.checkout();
		window.location.href = checkoutUrl;
	} catch (error) {
		toast.error('Could not start checkout', errorMessage(error));
		await cart.refresh().catch(() => {});
	}
}

export async function logout() {
	try {
		await api.logout();
	} catch (error) {
		toast.error('Could not sign out', errorMessage(error));
		return;
	}
	await goto('/');
}
