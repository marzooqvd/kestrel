import { ApiError, createApiClient } from '@shop/api';

export const api = createApiClient({ baseUrl: '/api' });

/** The sentence to show a person when a request fails. */
export function errorMessage(error: unknown): string {
	if (error instanceof ApiError) return error.problem.detail || error.problem.title;
	return 'Check your connection and try again.';
}

export const isNotFound = (error: unknown) => error instanceof ApiError && error.status === 404;

export type FormErrors = { fields: Record<string, string>; message: string };
export const noErrors: FormErrors = { fields: {}, message: '' };

/** Splits a failed form submit into messages for each field and one for the form when no field explains it. */
export function formErrors(error: unknown): FormErrors {
	const fields = error instanceof ApiError ? error.fieldErrors : {};
	return { fields, message: Object.keys(fields).length ? '' : errorMessage(error) };
}
