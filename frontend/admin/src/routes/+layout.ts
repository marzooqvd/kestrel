import { restoreSession } from '#lib/session.svelte.ts';

export const ssr = false;

export const load = restoreSession;
