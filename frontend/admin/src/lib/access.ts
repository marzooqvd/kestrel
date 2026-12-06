import type { Role, User } from '@shop/api';
import type { IconComponent } from '@shop/ui';
import ChartColumn from '@lucide/svelte/icons/chart-column';
import FolderTree from '@lucide/svelte/icons/folder-tree';
import LayoutTemplate from '@lucide/svelte/icons/layout-template';
import Package from '@lucide/svelte/icons/package';
import Receipt from '@lucide/svelte/icons/receipt';
import Users from '@lucide/svelte/icons/users';

export type Section = { href: string; label: string; icon: IconComponent; roles: readonly Role[] };

const staff = ['ADMIN', 'MANAGER'] as const;

/** Every admin section, in sidebar order. The sidebar and the route guard both read this table. */
export const sections: readonly Section[] = [
	{ href: '/', label: 'Overview', icon: ChartColumn, roles: staff },
	{ href: '/orders', label: 'Orders', icon: Receipt, roles: staff },
	{ href: '/products', label: 'Products', icon: Package, roles: staff },
	{ href: '/categories', label: 'Categories', icon: FolderTree, roles: staff },
	{ href: '/layout', label: 'Page layout', icon: LayoutTemplate, roles: staff },
	{ href: '/users', label: 'Users', icon: Users, roles: ['ADMIN'] }
];

/** Only staff may use the admin at all. A customer who signs in is signed straight back out. */
export const isStaff = (role: Role) => role === 'ADMIN' || role === 'MANAGER';

export const sectionsFor = (role: Role) => sections.filter((s) => s.roles.includes(role));

/** The section a path belongs to: `/products/123` is in Products, and `/` only matches itself. */
export function sectionOf(pathname: string): Section | undefined {
	return sections.find((s) =>
		s.href === '/' ? pathname === '/' : pathname === s.href || pathname.startsWith(`${s.href}/`)
	);
}

export const canVisit = (role: Role, pathname: string) =>
	sectionOf(pathname)?.roles.includes(role) ?? isStaff(role);

/**
 * Where the guard must send the browser, or null to stay. `user` is null when signed out,
 * and the session never holds a non-staff user.
 */
export function redirectFor(
	user: User | null,
	url: { pathname: string; search: string; searchParams: { get(name: string): string | null } }
): string | null {
	if (url.pathname === '/login') return user ? safeNext(url.searchParams.get('next')) : null;
	if (!user) {
		const next = url.pathname + url.search;
		return next === '/' ? '/login' : `/login?next=${encodeURIComponent(next)}`;
	}
	return canVisit(user.role, url.pathname) ? null : '/';
}

/** Only same-origin paths, so a crafted `?next=//evil.example` can't bounce a fresh login offsite. */
function safeNext(next: string | null): string {
	return next?.startsWith('/') && !/^\/[/\\]/.test(next) ? next : '/';
}
