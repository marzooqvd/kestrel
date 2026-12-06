<script lang="ts">
	type Props = {
		src?: string | null;
		/** Used for the alt text and the initials fallback. */
		name: string;
		size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl';
		class?: string;
	};

	let { src, name, size = 'md', class: className }: Props = $props();

	// Remember which src failed, so a new src gets a fresh try.
	let failedSrc = $state<string | null>(null);

	const initials = $derived(
		name
			.split(/\s+/)
			.filter(Boolean)
			.slice(0, 2)
			.map((part) => part[0]!.toUpperCase())
			.join('')
	);
</script>

<span class={['avatar', size, className]}>
	{#if src && src !== failedSrc}
		<img {src} alt={name} onerror={() => (failedSrc = src ?? null)} />
	{:else}
		<span role="img" aria-label={name}>{initials}</span>
	{/if}
</span>

<style>
	.avatar {
		--s: 2.25rem;
		display: inline-grid;
		place-items: center;
		flex: none;
		width: var(--s);
		height: var(--s);
		border-radius: var(--radius-full);
		overflow: hidden;
		background: var(--color-accent-subtle);
		color: var(--color-accent-text);
		box-shadow: inset 0 0 0 1px rgb(0 0 0 / 0.06);
		font-size: calc(var(--s) * 0.38);
		font-weight: var(--weight-semibold);
		letter-spacing: 0.02em;
		user-select: none;
	}
	.xs {
		--s: 1.5rem;
	}
	.sm {
		--s: 1.75rem;
	}
	.lg {
		--s: 3rem;
	}
	.xl {
		--s: 4.5rem;
	}
	img {
		width: 100%;
		height: 100%;
		object-fit: cover;
	}
</style>
