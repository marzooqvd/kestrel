import { ApiError, createApiClient } from '@shop/api';

export const api = createApiClient({ baseUrl: '/api' });

/** The sentence to show a person when a request fails. */
export function errorMessage(error: unknown): string {
	if (error instanceof ApiError) return error.problem.detail || error.problem.title;
	return 'Check your connection and try again.';
}

export const isNotFound = (error: unknown) => error instanceof ApiError && error.status === 404;
