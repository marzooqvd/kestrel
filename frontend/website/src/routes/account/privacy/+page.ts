import { api } from '#lib/api.ts';

export async function load({ parent }) {
	await parent();
	return { requests: await api.me.dataRequests() };
}
