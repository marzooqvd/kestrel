import { beforeNavigate } from '$app/navigation';

export function confirmLeavingWhen(dirty: () => boolean) {
	beforeNavigate(({ cancel, willUnload }) => {
		if (!dirty()) return;
		if (willUnload || !confirm('You have unsaved changes. Leave and discard them?')) cancel();
	});
}
