import { getContext, setContext } from 'svelte';

export type FieldContext = {
	readonly id: string;
	readonly describedBy: string | undefined;
	readonly invalid: boolean;
	readonly required: boolean;
};

const key = Symbol('field');

export const setFieldContext = (context: FieldContext) => setContext(key, context);
export const getFieldContext = () => getContext<FieldContext | undefined>(key);
