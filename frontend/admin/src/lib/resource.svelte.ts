import { ApiError } from '@shop/api';

/** What to tell a person when a request fails. */
export function errorMessage(error: unknown): string {
	if (error instanceof ApiError) return error.message || `The server answered ${error.status}.`;
	return 'Can’t reach the server. Check your connection and try again.';
}

/**
 * Loads data and reloads it whenever reactive state that `fetcher` reads before its first await
 * changes, such as URL query params. An answer that arrives after a newer request started is dropped.
 */
export function resource<T>(fetcher: () => Promise<T>) {
	const state = $state<{ data: T | undefined; error: string | null; loading: boolean }>({
		data: undefined,
		error: null,
		loading: true
	});
	let version = $state(0);

	$effect(() => {
		void version;
		let stale = false;
		state.loading = true;
		fetcher().then(
			(data) => {
				if (stale) return;
				state.data = data;
				state.error = null;
				state.loading = false;
			},
			(error: unknown) => {
				if (stale) return;
				state.error = errorMessage(error);
				state.loading = false;
			}
		);
		return () => {
			stale = true;
		};
	});

	return {
		get data() {
			return state.data;
		},
		/** Replaces the loaded data, such as with the response of a save. */
		set data(value: T | undefined) {
			state.data = value;
		},
		get error() {
			return state.error;
		},
		get loading() {
			return state.loading;
		},
		reload: () => version++
	};
}

/** The current path with some query params changed; null, undefined and '' remove a param. */
export function withParams(url: { href: string }, updates: Record<string, string | number | null | undefined>): string {
	const next = new URL(url.href);
	for (const [key, value] of Object.entries(updates)) {
		if (value === null || value === undefined || value === '') next.searchParams.delete(key);
		else next.searchParams.set(key, String(value));
	}
	return next.pathname + next.search;
}
