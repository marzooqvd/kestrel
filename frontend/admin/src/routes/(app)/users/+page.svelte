<script lang="ts">
	import { ApiError, type AdminUserPatch, type Role, type User } from '@shop/api';
	import { Alert, Avatar, Badge, Button, EmptyState, Field, Input, Modal, Select, Switch, Table, toast } from '@shop/ui';
	import UserPlus from '@lucide/svelte/icons/user-plus';
	import UserSearch from '@lucide/svelte/icons/user-search';
	import { goto } from '$app/navigation';
	import { page } from '$app/state';
	import { api } from '#lib/api.ts';
	import { formatDate } from '#lib/format.ts';
	import { errorMessage, resource, withParams } from '#lib/resource.svelte.ts';
	import { session } from '#lib/session.svelte.ts';
	import ListPanel from '#lib/components/ListPanel.svelte';
	import PageHeader from '#lib/components/PageHeader.svelte';
	import SearchInput from '#lib/components/SearchInput.svelte';

	const params = $derived(page.url.searchParams);
	const users = resource(() =>
		api.admin.users.list({
			q: params.get('q') ?? undefined,
			role: (params.get('role') as Role | null) ?? undefined,
			page: Number(params.get('page') ?? 0),
			size: 20
		})
	);
	const filter = (updates: Record<string, string | null>) =>
		goto(withParams(page.url, { page: null, ...updates }), { reset: false, replace: true });

	const roles: { value: Role; label: string }[] = [
		{ value: 'ADMIN', label: 'Admin' },
		{ value: 'MANAGER', label: 'Manager' },
		{ value: 'CUSTOMER', label: 'Customer' }
	];
	const columns = [
		{ key: 'user', label: 'User' },
		{ key: 'role', label: 'Role', width: '10rem' },
		{ key: 'active', label: 'Status', width: '9rem' },
		{ key: 'joined', label: 'Joined', width: '9rem' }
	];

	let busy = $state<string | null>(null);

	async function update(user: User, patch: AdminUserPatch) {
		busy = user.id;
		try {
			const saved = await api.admin.users.update(user.id, patch);
			if (users.data) users.data = { ...users.data, content: users.data.content.map((u) => (u.id === saved.id ? saved : u)) };
			toast.success('User updated', `${saved.firstName} ${saved.lastName}`);
		} catch (e) {
			toast.error('Couldn’t update the user', errorMessage(e));
			users.reload(); // put the control back to the stored value
		} finally {
			busy = null;
		}
	}

	const blank = () => ({ firstName: '', lastName: '', email: '', password: '', role: 'MANAGER' as Role });
	let createOpen = $state(false);
	let form = $state(blank());
	let errors = $state<Record<string, string>>({});
	let formError = $state<string | null>(null);
	let creating = $state(false);

	function openCreate() {
		form = blank();
		errors = {};
		formError = null;
		createOpen = true;
	}

	async function create(event: SubmitEvent) {
		event.preventDefault();
		errors = {};
		formError = null;
		if (form.password.length < 8) errors.password = 'Use at least 8 characters.';
		for (const key of ['firstName', 'lastName', 'email'] as const) if (!form[key].trim()) errors[key] = 'Required.';
		if (Object.keys(errors).length) return;
		creating = true;
		try {
			const user = await api.admin.users.create({ ...form, email: form.email.trim() });
			toast.success('Staff user created', `${user.firstName} can now sign in to the admin.`);
			createOpen = false;
			users.reload();
		} catch (e) {
			formError = errorMessage(e);
			if (e instanceof ApiError) errors = e.fieldErrors;
		} finally {
			creating = false;
		}
	}
</script>

<PageHeader title="Users" description="Staff and customer accounts. Only admins see this page.">
	{#snippet actions()}
		<Button onclick={openCreate}><UserPlus size={16} aria-hidden="true" />New staff user</Button>
	{/snippet}
</PageHeader>

<ListPanel
	data={users.data}
	loading={users.loading}
	error={users.error}
	onretry={users.reload}
	onpage={(p) => goto(withParams(page.url, { page: p || null }), { reset: false })}
>
	{#snippet toolbar()}
		<SearchInput label="Search users" placeholder="Name or email" value={params.get('q') ?? ''} onsearch={(q) => filter({ q })} />
		<Select
			size="sm"
			aria-label="Role"
			value={params.get('role') ?? ''}
			options={[{ value: '', label: 'All roles' }, ...roles]}
			onchange={(e) => filter({ role: e.currentTarget.value })}
		/>
	{/snippet}

	<Table dense {columns} rows={users.data?.content ?? []} caption="Users">
		{#snippet cell(user: User, column)}
			{@const name = `${user.firstName} ${user.lastName}`}
			{@const self = user.id === session.user?.id}
			{#if column.key === 'user'}
				<div class="user">
					<Avatar src={user.avatarUrl} {name} size="sm" />
					<div class="names">
						<span class="name">{name} {#if self}<Badge size="sm">You</Badge>{/if}</span>
						<span class="subtle">{user.email}</span>
					</div>
				</div>
			{:else if column.key === 'role'}
				<Select
					size="sm"
					aria-label="Role for {name}"
					title={self ? 'You can’t change your own role' : undefined}
					value={user.role}
					options={roles}
					disabled={self || busy === user.id}
					onchange={(e) => update(user, { role: e.currentTarget.value as Role })}
				/>
			{:else if column.key === 'active'}
				<Switch
					checked={user.active}
					aria-label="{name} can sign in"
					title={self ? 'You can’t deactivate yourself' : undefined}
					disabled={self || busy === user.id}
					onchange={(e) => update(user, { active: e.currentTarget.checked })}
				>
					{user.active ? 'Active' : 'Inactive'}
				</Switch>
			{:else}
				<span class="muted nowrap">{formatDate(user.createdAt)}</span>
			{/if}
		{/snippet}
		{#snippet empty()}
			<EmptyState icon={UserSearch} title="No users match" description="Try another name, email or role." />
		{/snippet}
	</Table>
</ListPanel>

<Modal bind:open={createOpen} title="New staff user" description="They sign in to the admin with this email and password." dismissible={false}>
	<form id="user-form" class="form" onsubmit={create}>
		{#if formError}<Alert tone="danger">{formError}</Alert>{/if}
		<div class="row">
			<Field label="First name" required error={errors.firstName}><Input bind:value={form.firstName} autocomplete="off" /></Field>
			<Field label="Last name" required error={errors.lastName}><Input bind:value={form.lastName} autocomplete="off" /></Field>
		</div>
		<Field label="Email" required error={errors.email}><Input type="email" bind:value={form.email} autocomplete="off" /></Field>
		<Field label="Password" required hint="At least 8 characters. Share it with them securely." error={errors.password}>
			<Input type="password" bind:value={form.password} autocomplete="new-password" />
		</Field>
		<Field label="Role" error={errors.role}>
			<Select bind:value={form.role} options={roles.filter((r) => r.value !== 'CUSTOMER')} />
		</Field>
	</form>
	{#snippet footer()}
		<Button variant="secondary" onclick={() => (createOpen = false)}>Cancel</Button>
		<Button type="submit" form="user-form" loading={creating}>Create user</Button>
	{/snippet}
</Modal>

<style>
	.user {
		display: flex;
		align-items: center;
		gap: var(--space-3);
	}
	.names {
		display: grid;
		min-width: 0;
		line-height: 1.3;
	}
	.name {
		display: inline-flex;
		align-items: center;
		gap: var(--space-2);
		font-weight: var(--weight-medium);
	}
	.form {
		display: grid;
		gap: var(--space-5);
	}
	.row {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: var(--space-3);
	}
</style>
