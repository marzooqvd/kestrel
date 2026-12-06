import type { ProductDetail, ProductSummary } from '@shop/api';
import { api } from './api.ts';

/**
 * Products for the preview's related block: active products from the same category. The admin list
 * works for inactive and unsaved products too, where the public related endpoint would 404.
 */
export async function relatedFor(product: ProductDetail): Promise<ProductSummary[]> {
	const page = await api.admin.products.list({ category: product.category.id, active: true, size: 13 });
	return page.content.filter((p) => p.id !== product.id).slice(0, 12);
}
