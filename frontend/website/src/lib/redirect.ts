import { redirect } from '@sveltejs/kit';
import { api } from './api';

export function loginHref(returnTo: string): string {
	return `/login?redirect=${encodeURIComponent(returnTo)}`;
}

export function safeRedirect(value: string | null | undefined, fallback = '/'): string {
	if (!value || !value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return fallback;
	return value;
}

export async function guestOnly({ parent, url }: { parent: () => Promise<unknown>; url: URL }) {
	await parent();
	const next = safeRedirect(url.searchParams.get('redirect'));
	if (api.getUser()) redirect(307, next);
	return { next };
}

export async function requireSignIn({ parent, url }: { parent: () => Promise<unknown>; url: URL }) {
	await parent();
	if (!api.getUser()) redirect(307, loginHref(url.pathname + url.search));
}
