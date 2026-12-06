import type { AdminProduct, Layout, ProductInput } from '@shop/api';
import { amountText, parseAmount } from './money.ts';

/** What the product form edits. Price and stock stay as typed text until saving. */
export type ProductDraft = {
	name: string;
	slug: string;
	description: string;
	price: string;
	currency: string;
	stock: string;
	categoryId: string;
	images: string[];
	attributes: { key: string; value: string }[];
	active: boolean;
	layoutOverride: Layout | null;
};

export const currencies = ['usd', 'eur', 'gbp', 'cad', 'aud'].map((c) => ({ value: c, label: c.toUpperCase() }));

export const emptyDraft = (): ProductDraft => ({
	name: '',
	slug: '',
	description: '',
	price: '',
	currency: 'usd',
	stock: '0',
	categoryId: '',
	images: [],
	attributes: [],
	active: true,
	layoutOverride: null
});

export function draftFrom(p: AdminProduct): ProductDraft {
	return {
		name: p.name,
		slug: p.slug,
		description: p.description,
		price: amountText(p.priceCents, p.currency),
		currency: p.currency,
		stock: String(p.stock),
		categoryId: p.categoryId,
		images: [...p.images],
		attributes: Object.entries(p.attributes).map(([key, value]) => ({ key, value })),
		active: p.active,
		layoutOverride: p.layoutOverride && structuredClone(p.layoutOverride)
	};
}

/**
 * Turns the draft into the API's input, or the errors to show per field. Error keys match the
 * API's field names, so client and server errors land in the same place.
 */
export function toInput(d: ProductDraft): { input: ProductInput } | { errors: Record<string, string> } {
	const errors: Record<string, string> = {};
	const priceCents = parseAmount(d.price, d.currency);
	const stock = Number(d.stock);
	if (!d.name.trim()) errors.name = 'Give the product a name.';
	if (priceCents === null) errors.priceCents = 'Enter a price such as 68 or 68.50.';
	if (!Number.isInteger(stock) || stock < 0 || d.stock.trim() === '') errors.stock = 'Stock is a whole number, 0 or more.';
	if (!d.categoryId) errors.categoryId = 'Choose a category.';
	const keys = d.attributes.map((a) => a.key.trim()).filter(Boolean);
	if (new Set(keys).size !== keys.length) errors.attributes = 'Each attribute name can appear only once.';
	if (Object.keys(errors).length) return { errors };

	return {
		input: {
			name: d.name.trim(),
			slug: d.slug.trim() || undefined,
			description: d.description,
			priceCents: priceCents!,
			currency: d.currency,
			stock,
			categoryId: d.categoryId,
			images: d.images,
			attributes: Object.fromEntries(d.attributes.filter((a) => a.key.trim()).map((a) => [a.key.trim(), a.value])),
			active: d.active,
			layoutOverride: d.layoutOverride
		}
	};
}
