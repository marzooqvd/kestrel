import type { Tone } from '../types';

/** Same threshold as the admin dashboard's low-stock list (stock ≤ 5). */
const LOW_STOCK = 5;

export function stockStatus(stock: number): { tone: Tone; label: string } {
	if (stock <= 0) return { tone: 'danger', label: 'Sold out' };
	if (stock <= LOW_STOCK) return { tone: 'warning', label: `Only ${stock} left` };
	return { tone: 'success', label: 'In stock' };
}
