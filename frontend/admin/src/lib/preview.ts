import type { ProductDetail, ProductSummary } from '@shop/api';
import { api } from './api.ts';

export async function relatedFor(product: ProductDetail): Promise<ProductSummary[]> {
	const page = await api.admin.products.list({ category: product.category.id, active: true, size: 13 });
	return page.content.filter((p) => p.id !== product.id).slice(0, 12);
}
