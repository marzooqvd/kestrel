<script lang="ts">
	import Camera from '@lucide/svelte/icons/camera';
	import { Avatar, Button, Card, Field, Input, toast } from '@shop/ui';
	import { api, errorMessage, formErrors, noErrors } from '#lib/api.ts';
	import { session } from '#lib/state.svelte.ts';

	const MAX_AVATAR_BYTES = 5 * 1024 * 1024;

	// The account layout only renders for a signed-in shopper.
	const user = $derived(session.user!);
	let fileInput: HTMLInputElement;
	let uploading = $state(false);
	let saving = $state(false);
	let profileErrors = $state.raw(noErrors);
	let changing = $state(false);
	let passwordErrors = $state.raw(noErrors);

	async function uploadAvatar(event: Event & { currentTarget: HTMLInputElement }) {
		const input = event.currentTarget;
		const file = input.files?.[0];
		input.value = '';
		if (!file) return;
		if (file.size > MAX_AVATAR_BYTES) return void toast.error('That image is too large', 'Choose one under 5 MB.');
		uploading = true;
		try {
			await api.me.uploadAvatar(file);
			toast.success('Photo updated');
		} catch (error) {
			toast.error('Could not upload your photo', errorMessage(error));
		} finally {
			uploading = false;
		}
	}

	async function saveProfile(event: SubmitEvent) {
		event.preventDefault();
		const form = new FormData(event.currentTarget as HTMLFormElement);
		saving = true;
		profileErrors = noErrors;
		try {
			await api.me.update({
				firstName: String(form.get('firstName')).trim(),
				lastName: String(form.get('lastName')).trim()
			});
			toast.success('Profile saved');
		} catch (error) {
			profileErrors = formErrors(error);
		} finally {
			saving = false;
		}
	}

	async function changePassword(event: SubmitEvent) {
		event.preventDefault();
		const formElement = event.currentTarget as HTMLFormElement;
		const form = new FormData(formElement);
		const newPassword = String(form.get('newPassword'));
		if (newPassword !== form.get('confirmPassword')) {
			passwordErrors = { fields: { confirmPassword: 'The passwords don’t match.' }, message: '' };
			return;
		}
		changing = true;
		passwordErrors = noErrors;
		try {
			await api.me.changePassword({ currentPassword: String(form.get('currentPassword')), newPassword });
			formElement.reset();
			toast.success('Password changed');
		} catch (error) {
			passwordErrors = formErrors(error);
		} finally {
			changing = false;
		}
	}
</script>

<svelte:head>
	<title>Profile · Kestrel</title>
</svelte:head>

<Card title="Profile" description="Your name appears on orders and receipts." padding="lg">
	<div class="avatar-row">
		<Avatar src={user.avatarUrl} name="{user.firstName} {user.lastName}" size="xl" />
		<div class="avatar-actions">
			<Button variant="secondary" size="sm" loading={uploading} onclick={() => fileInput.click()}>
				<Camera size={15} aria-hidden="true" /> Change photo
			</Button>
			<p class="hint">JPEG, PNG or WebP, up to 5 MB.</p>
		</div>
		<input
			bind:this={fileInput}
			type="file"
			accept="image/jpeg,image/png,image/webp"
			class="k-sr-only"
			tabindex="-1"
			aria-hidden="true"
			onchange={uploadAvatar}
		/>
	</div>

	<form class="form" onsubmit={saveProfile}>
		<p class="form-error" role="alert">{profileErrors.message}</p>
		<div class="row">
			<Field label="First name" error={profileErrors.fields.firstName}>
				<Input name="firstName" value={user.firstName} autocomplete="given-name" required />
			</Field>
			<Field label="Last name" error={profileErrors.fields.lastName}>
				<Input name="lastName" value={user.lastName} autocomplete="family-name" required />
			</Field>
		</div>
		<Field label="Email" hint="Your email can’t be changed here yet.">
			<Input type="email" value={user.email} disabled />
		</Field>
		<div class="actions"><Button type="submit" loading={saving}>Save changes</Button></div>
	</form>
</Card>

<Card title="Password" description="Use at least 8 characters." padding="lg">
	<form class="form" onsubmit={changePassword}>
		<p class="form-error" role="alert">{passwordErrors.message}</p>
		<Field label="Current password" error={passwordErrors.fields.currentPassword}>
			<Input type="password" name="currentPassword" autocomplete="current-password" required />
		</Field>
		<div class="row">
			<Field label="New password" error={passwordErrors.fields.newPassword}>
				<Input type="password" name="newPassword" autocomplete="new-password" minlength={8} required />
			</Field>
			<Field label="Confirm new password" error={passwordErrors.fields.confirmPassword}>
				<Input type="password" name="confirmPassword" autocomplete="new-password" minlength={8} required />
			</Field>
		</div>
		<div class="actions"><Button type="submit" variant="secondary" loading={changing}>Change password</Button></div>
	</form>
</Card>

<style>
	.avatar-row {
		display: flex;
		align-items: center;
		gap: var(--space-5);
		margin-bottom: var(--space-6);
	}
	.avatar-actions {
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		gap: var(--space-1-5);
	}
	.hint {
		font-size: var(--text-xs);
		color: var(--color-text-muted);
	}
	.form {
		display: flex;
		flex-direction: column;
		gap: var(--space-5);
	}
	.form-error {
		font-size: var(--text-sm);
		color: var(--color-danger-text);
	}
	.form-error:empty {
		display: none;
	}
	.row {
		display: grid;
		grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
		gap: var(--space-5) var(--space-4);
	}
	.actions {
		display: flex;
		justify-content: flex-end;
	}
</style>
