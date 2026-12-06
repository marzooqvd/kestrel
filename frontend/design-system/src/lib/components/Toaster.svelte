<script lang="ts">
	import { flip } from 'svelte/animate';
	import { fly } from 'svelte/transition';
	import { cubicOut } from 'svelte/easing';
	import X from '@lucide/svelte/icons/x';
	import { toneIcons } from './tone-icons';
	import { dismissToast, toasts } from './toast.svelte';
</script>

<section class="toaster" aria-label="Notifications" aria-live="polite" aria-relevant="additions">
	{#each toasts as item (item.id)}
		{@const Icon = toneIcons[item.tone]}
		<div
			class={['toast', `k-tone-${item.tone}`]}
			role={item.tone === 'danger' ? 'alert' : 'status'}
			animate:flip={{ duration: 220 }}
			in:fly={{ y: 16, duration: 260, easing: cubicOut }}
			out:fly={{ x: 24, duration: 180 }}
		>
			<span class="icon"><Icon size={18} aria-hidden="true" /></span>
			<div class="text">
				<p class="title">{item.title}</p>
				{#if item.description}<p class="description">{item.description}</p>{/if}
			</div>
			<button type="button" class="close" aria-label="Dismiss" onclick={() => dismissToast(item.id)}>
				<X size={15} aria-hidden="true" />
			</button>
		</div>
	{/each}
</section>

<style>
	.toaster {
		position: fixed;
		z-index: var(--z-toast);
		right: var(--space-5);
		bottom: var(--space-5);
		display: flex;
		flex-direction: column;
		align-items: flex-end;
		gap: var(--space-2);
		width: min(24rem, calc(100vw - 2 * var(--space-5)));
		pointer-events: none;
	}
	.toast {
		display: flex;
		align-items: flex-start;
		gap: var(--space-3);
		width: 100%;
		padding: var(--space-3) var(--space-3) var(--space-3) var(--space-4);
		border-radius: var(--radius-lg);
		background: var(--color-surface-inverse);
		color: var(--color-text-inverse);
		box-shadow: var(--shadow-lg);
		pointer-events: auto;
	}
	.icon {
		display: flex;
		flex: none;
		margin-top: 1px;
		color: var(--tone-border);
	}
	.k-tone-neutral .icon {
		color: var(--color-text-inverse-subtle);
	}
	.text {
		flex: 1;
		min-width: 0;
	}
	.title {
		font-size: var(--text-sm);
		font-weight: var(--weight-medium);
	}
	.description {
		margin-top: var(--space-0-5);
		font-size: var(--text-sm);
		color: var(--color-text-inverse-muted);
	}
	.close {
		display: flex;
		flex: none;
		padding: var(--space-1);
		border-radius: var(--radius-sm);
		color: var(--color-text-inverse-subtle);
		transition: color var(--duration-fast);
	}
	.close:hover {
		color: var(--color-text-inverse);
		background: rgb(255 255 255 / 0.08);
	}
	@media (max-width: 599px) {
		.toaster {
			right: 50%;
			translate: 50% 0;
			bottom: var(--space-4);
		}
	}
</style>
