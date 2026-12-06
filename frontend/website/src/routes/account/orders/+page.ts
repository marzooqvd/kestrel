import { api } from '#lib/api.ts';

export async function load({ url, parent }) {
	await parent();
	const page = Math.max(0, Number.parseInt(url.searchParams.get('page') ?? '1', 10) - 1 || 0);
	return { orders: await api.orders.list({ page, size: 10 }) };
}
