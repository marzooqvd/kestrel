<script module lang="ts">
	import type { IconComponent } from '../types';

	export type MenuItem = {
		label: string;
		icon?: IconComponent;
		/** A link item. Without it the item is a button that calls onselect. */
		href?: string;
		onselect?: () => void;
		danger?: boolean;
		disabled?: boolean;
	};
	/** Spread these onto the trigger button: they wire up the ARIA state and the keyboard. */
	export type MenuTriggerProps = {
		id: string;
		'aria-haspopup': 'menu';
		'aria-expanded': boolean;
		'aria-controls': string;
		onclick: (event: MouseEvent) => void;
		onkeydown: (event: KeyboardEvent) => void;
	};
</script>

<script lang="ts">
	import type { Snippet } from 'svelte';

	type Props = {
		items: MenuItem[];
		trigger: Snippet<[MenuTriggerProps]>;
		/** Content above the items that isn't an action, such as the signed-in user. */
		header?: Snippet;
		/** Which edge of the trigger the panel lines up with. */
		align?: 'start' | 'end';
		class?: string;
	};

	const uid = $props.id();
	let { items, trigger, header, align = 'end', class: className }: Props = $props();

	let open = $state(false);
	let root: HTMLDivElement;
	let menu = $state<HTMLDivElement>();
	const triggerId = `${uid}-trigger`;
	const menuId = `${uid}-menu`;

	const enabledItems = () =>
		[...(menu?.querySelectorAll<HTMLElement>('[role="menuitem"]:not([aria-disabled="true"])') ?? [])];

	async function show(focus: 'first' | 'last') {
		open = true;
		await Promise.resolve();
		const list = enabledItems();
		(focus === 'first' ? list[0] : list.at(-1))?.focus();
	}

	function close(returnFocus = true) {
		open = false;
		if (returnFocus) document.getElementById(triggerId)?.focus();
	}

	const triggerProps: MenuTriggerProps = {
		id: triggerId,
		'aria-haspopup': 'menu',
		get 'aria-expanded'() {
			return open;
		},
		'aria-controls': menuId,
		onclick: () => (open ? close() : show('first')),
		onkeydown: (event) => {
			if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
				event.preventDefault();
				show(event.key === 'ArrowDown' ? 'first' : 'last');
			}
		}
	};

	function onMenuKeydown(event: KeyboardEvent) {
		const list = enabledItems();
		const at = list.indexOf(document.activeElement as HTMLElement);
		const target = {
			ArrowDown: list[(at + 1) % list.length],
			ArrowUp: list[(at - 1 + list.length) % list.length],
			Home: list[0],
			End: list.at(-1)
		}[event.key];
		if (target) {
			event.preventDefault();
			target.focus();
		} else if (event.key === 'Escape') {
			event.preventDefault();
			close();
		} else if (event.key === 'Tab') {
			close(false);
		}
	}

	function select(item: MenuItem) {
		if (item.disabled) return;
		close();
		item.onselect?.();
	}

	// A press anywhere outside closes the menu without stealing focus from what was pressed.
	$effect(() => {
		if (!open) return;
		const onpointerdown = (event: PointerEvent) => {
			if (!root.contains(event.target as Node)) close(false);
		};
		window.addEventListener('pointerdown', onpointerdown);
		return () => window.removeEventListener('pointerdown', onpointerdown);
	});
</script>

<div class={['menu-root', className]} bind:this={root}>
	{@render trigger(triggerProps)}
	{#if open}
		<div class={['panel', align]}>
			{#if header}<div class="header">{@render header()}</div>{/if}
			<div bind:this={menu} id={menuId} role="menu" aria-labelledby={triggerId} tabindex="-1" onkeydown={onMenuKeydown}>
				{#each items as item (item.label)}
					{#if item.href && !item.disabled}
						<a role="menuitem" tabindex="-1" href={item.href} class={['item', { danger: item.danger }]} onclick={() => select(item)}>
							{#if item.icon}<item.icon size={16} aria-hidden="true" />{/if}
							{item.label}
						</a>
					{:else}
						<button
							type="button"
							role="menuitem"
							tabindex="-1"
							aria-disabled={item.disabled || undefined}
							class={['item', { danger: item.danger }]}
							onclick={() => select(item)}
						>
							{#if item.icon}<item.icon size={16} aria-hidden="true" />{/if}
							{item.label}
						</button>
					{/if}
				{/each}
			</div>
		</div>
	{/if}
</div>

<style>
	.menu-root {
		position: relative;
		display: inline-flex;
	}
	.panel {
		position: absolute;
		top: calc(100% + var(--space-1-5));
		z-index: var(--z-dropdown);
		min-width: 13rem;
		padding: var(--space-1);
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface);
		box-shadow: var(--shadow-lg);
		animation: menu-in var(--duration-fast) var(--ease-out);
	}
	.start {
		left: 0;
	}
	.end {
		right: 0;
	}
	.header {
		padding: var(--space-2) var(--space-2-5) var(--space-2-5);
		margin-bottom: var(--space-1);
		border-bottom: 1px solid var(--color-border-subtle);
		font-size: var(--text-sm);
	}
	[role='menu'] {
		display: grid;
		outline: none;
	}
	.item {
		display: flex;
		align-items: center;
		gap: var(--space-2-5);
		min-height: 2.25rem;
		padding: 0 var(--space-2-5);
		border-radius: var(--radius-sm);
		color: var(--color-text);
		font-size: var(--text-sm);
		text-align: start;
		text-decoration: none;
		cursor: pointer;
	}
	.item :global(svg) {
		color: var(--color-text-subtle);
	}
	.item:hover {
		background: var(--color-fill-hover);
	}
	/* Focus moves with the arrow keys, so the focused item carries the highlight instead of a ring. */
	.item:focus {
		outline: none;
		box-shadow: none;
		background: var(--color-fill-active);
	}
	.item[aria-disabled='true'] {
		color: var(--color-text-disabled);
		cursor: not-allowed;
		background: none;
	}
	.danger,
	.danger :global(svg) {
		color: var(--color-danger-text);
	}
	.danger:hover,
	.danger:focus {
		background: var(--color-danger-subtle);
	}
	@keyframes menu-in {
		from {
			opacity: 0;
			transform: translateY(-4px);
		}
	}
</style>
