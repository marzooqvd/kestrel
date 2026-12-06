import { beforeNavigate } from '$app/navigation';

/** Asks before leaving a page with unsaved changes, including closing or reloading the tab. */
export function confirmLeavingWhen(dirty: () => boolean) {
	beforeNavigate(({ cancel, willUnload }) => {
		if (!dirty()) return;
		// On unload, cancelling makes the browser show its own "leave site?" prompt.
		if (willUnload || !confirm('You have unsaved changes. Leave and discard them?')) cancel();
	});
}
