import type { Category } from '@shop/api';
import type { SelectOption } from '@shop/ui';

/** Top-level categories followed by their subcategories, for a native select. */
export function categoryOptions(tree: Category[]): SelectOption[] {
	return tree.flatMap((c) => [
		{ value: c.id, label: c.name },
		...c.children.map((child) => ({ value: child.id, label: `${c.name} › ${child.name}` }))
	]);
}
