/** The login page, set to come back to `returnTo` afterwards. */
export function loginHref(returnTo: string): string {
	return `/login?redirect=${encodeURIComponent(returnTo)}`;
}

/** A `?redirect=` value is only followed when it is a path on this site, so a link can't bounce users elsewhere. */
export function safeRedirect(value: string | null | undefined, fallback = '/'): string {
	if (!value || !value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) return fallback;
	return value;
}
