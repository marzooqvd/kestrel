import { redirect } from '@sveltejs/kit';
import { api } from './api';

/** The login page, set to come back to `returnTo` afterwards. */
export function loginHref(returnTo: string): string {
	return `/login?redirect=${encodeURIComponent(returnTo)}`;
}

/** A `?redirect=` value is only followed when it is a path on this site, so a link can't bounce users elsewhere. */
export function safeRedirect(value: string | null | undefined, fallback = '/'): string {
	if (!value || !value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return fallback;
	return value;
}

/** The load function for login and register: a signed-in shopper goes straight on to `?redirect=`. */
export async function guestOnly({ parent, url }: { parent: () => Promise<unknown>; url: URL }) {
	await parent();
	const next = safeRedirect(url.searchParams.get('redirect'));
	if (api.getUser()) redirect(307, next);
	return { next };
}

/** A load function for pages that need a signed-in shopper: guests go to login and come back. */
export async function requireSignIn({ parent, url }: { parent: () => Promise<unknown>; url: URL }) {
	await parent();
	if (!api.getUser()) redirect(307, loginHref(url.pathname + url.search));
}
