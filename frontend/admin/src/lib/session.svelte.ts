import type { User } from '@shop/api';
import { api } from './api';
import { isStaff } from './access';

/** The signed-in staff member. `ready` turns true once the page-load restore has settled. */
export const session = $state<{ user: User | null; ready: boolean }>({ user: null, ready: false });

// A failed refresh mid-session reports null here, and the root layout's guard sends the user to login.
api.onAuthChange((user) => {
	session.user = user && isStaff(user.role) ? user : null;
});

export async function restoreSession() {
	try {
		const user = await api.restoreSession();
		if (user && !isStaff(user.role)) await api.logout();
	} catch {
		// API unreachable: treat as signed out, the login form reports errors from here on.
	} finally {
		session.ready = true;
	}
}

/** Signs in, or signs a non-staff account straight back out and reports it as forbidden. */
export async function signIn(email: string, password: string): Promise<'ok' | 'forbidden'> {
	const user = await api.login({ email, password });
	if (isStaff(user.role)) return 'ok';
	await api.logout().catch(() => {});
	return 'forbidden';
}
