import { error } from '@sveltejs/kit';
import { isUnreachable, type User } from '@shop/api';
import { api } from './api';
import { isStaff } from './access';

export const session = $state<{ user: User | null }>({ user: null });

// A failed refresh mid-session reports null here, and the root layout's guard sends the user to login.
api.onAuthChange((user) => {
	session.user = user && isStaff(user.role) ? user : null;
});

export async function restoreSession() {
	try {
		const user = await api.restoreSession();
		if (user && !isStaff(user.role)) await api.logout();
	} catch (e) {
		if (!isUnreachable(e)) throw e;
		error(503, 'We can’t reach the store right now. Check your connection and try again.');
	}
}

/** Signs in, or signs a non-staff account straight back out and reports it as forbidden. */
export async function signIn(email: string, password: string): Promise<'ok' | 'forbidden'> {
	const user = await api.login({ email, password });
	if (isStaff(user.role)) return 'ok';
	await api.logout();
	return 'forbidden';
}
