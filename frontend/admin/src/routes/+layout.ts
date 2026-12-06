import { restoreSession } from '#lib/session.svelte.ts';

// The admin is a client-only SPA behind a login, so there is nothing to render on a server.
export const ssr = false;

export const load = restoreSession;
