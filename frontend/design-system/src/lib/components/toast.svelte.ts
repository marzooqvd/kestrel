export type ToastTone = 'neutral' | 'success' | 'warning' | 'danger' | 'info';
export type ToastOptions = {
	title: string;
	description?: string;
	tone?: ToastTone;
	/** Milliseconds before it closes on its own. 0 keeps it until dismissed. */
	duration?: number;
};
export type ToastItem = Required<Omit<ToastOptions, 'description'>> & { id: number; description?: string };

/** The live queue that Toaster renders. One per page, since the module is a singleton. */
export const toasts: ToastItem[] = $state([]);

let nextId = 0;

export function dismissToast(id: number) {
	const index = toasts.findIndex((t) => t.id === id);
	if (index >= 0) toasts.splice(index, 1);
}

function show(options: ToastOptions): number {
	const id = ++nextId;
	const item = { tone: 'neutral' as const, duration: options.tone === 'danger' ? 7000 : 4500, ...options, id };
	toasts.push(item);
	if (item.duration > 0) setTimeout(() => dismissToast(id), item.duration);
	return id;
}

type Shorthand = (title: string, description?: string) => number;

/** Shows a toast. Render one <Toaster /> in the app's root layout. Returns an id for dismissToast. */
export const toast: ((options: ToastOptions | string) => number) & {
	success: Shorthand;
	error: Shorthand;
	warning: Shorthand;
	info: Shorthand;
} = Object.assign((options: ToastOptions | string) => show(typeof options === 'string' ? { title: options } : options), {
	success: (title: string, description?: string) => show({ title, description, tone: 'success' }),
	error: (title: string, description?: string) => show({ title, description, tone: 'danger' }),
	warning: (title: string, description?: string) => show({ title, description, tone: 'warning' }),
	info: (title: string, description?: string) => show({ title, description, tone: 'info' })
});
