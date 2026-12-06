<script lang="ts">
	import type { Snippet } from 'svelte';
	import Button, { type ButtonSize, type ButtonVariant } from './Button.svelte';

	type Props = {
		/** The trigger button's content. */
		trigger: Snippet;
		/** Accessible name, for a trigger without visible text. */
		label?: string;
		variant?: ButtonVariant;
		size?: ButtonSize;
		/** Which edge of the trigger the panel lines up with. */
		align?: 'start' | 'end';
		class?: string;
		/** The panel. Clicking a link or button in it closes it. */
		children: Snippet;
	};

	const uid = $props.id();
	let { trigger, label, variant = 'ghost', size = 'md', align = 'start', class: className, children }: Props = $props();

	let anchor: HTMLDivElement;
	let panel: HTMLDivElement;
	const gap = 6;
	const margin = 8;

	// The native popover gives Escape, outside-click dismissal, focus return and the top layer; this only places it.
	function place(event: ToggleEvent) {
		if (event.newState !== 'open') return;
		const rect = anchor.getBoundingClientRect();
		panel.style.top = `${rect.bottom + gap}px`;
		panel.style.left = align === 'start' ? `${Math.max(margin, rect.left)}px` : 'auto';
		panel.style.right = align === 'end' ? `${Math.max(margin, innerWidth - rect.right)}px` : 'auto';
	}

	function keepOnScreen() {
		const overflow = panel.getBoundingClientRect().right - (innerWidth - margin);
		if (align === 'start' && overflow > 0) panel.style.left = `${Math.max(margin, panel.offsetLeft - overflow)}px`;
	}

	function closeOnChoice(event: MouseEvent) {
		if ((event.target as Element).closest('a, button')) panel.hidePopover();
	}
</script>

<div class={['popover', className]} bind:this={anchor}>
	<Button {variant} {size} popovertarget="{uid}-panel" aria-label={label}>{@render trigger()}</Button>
	<div
		bind:this={panel}
		id="{uid}-panel"
		class="panel"
		popover="auto"
		onbeforetoggle={place}
		ontoggle={(e) => e.newState === 'open' && keepOnScreen()}
		onclick={closeOnChoice}
		role="presentation"
	>
		{@render children()}
	</div>
</div>

<style>
	.popover {
		display: inline-flex;
	}
	.panel {
		position: fixed;
		inset: auto;
		margin: 0;
		min-width: 13rem;
		max-width: calc(100vw - 1rem);
		max-height: calc(100dvh - 6rem);
		overflow: auto;
		padding: var(--space-1-5);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		color: var(--color-text);
		box-shadow: var(--shadow-lg);
		opacity: 0;
		transform: translateY(-4px);
		transition:
			opacity var(--duration-fast) var(--ease-out),
			transform var(--duration-fast) var(--ease-out),
			overlay var(--duration-fast) allow-discrete,
			display var(--duration-fast) allow-discrete;
	}
	.panel:popover-open {
		opacity: 1;
		transform: none;
	}
	@starting-style {
		.panel:popover-open {
			opacity: 0;
			transform: translateY(-4px);
		}
	}
</style>
