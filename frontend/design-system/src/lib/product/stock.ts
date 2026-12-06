import type { ProductSummary } from '@shop/api';
import type { Tone } from '../types';

export function stockStatus({ stock, lowStock }: Pick<ProductSummary, 'stock' | 'lowStock'>): { tone: Tone; label: string } {
	if (stock <= 0) return { tone: 'danger', label: 'Sold out' };
	if (lowStock) return { tone: 'warning', label: `Only ${stock} left` };
	return { tone: 'success', label: 'In stock' };
}
