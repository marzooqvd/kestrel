import { api } from '#lib/api.ts';

export async function load({ parent }) {
	await parent();
	return { cards: await api.me.cards() };
}
