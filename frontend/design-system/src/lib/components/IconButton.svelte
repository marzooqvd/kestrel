<script lang="ts">
	import type { HTMLButtonAttributes } from 'svelte/elements';
	import type { IconComponent } from '../types';
	import Button, { type ButtonSize, type ButtonVariant } from './Button.svelte';

	type Props = Omit<HTMLButtonAttributes, 'children'> & {
		icon: IconComponent;
		/** Accessible name, also shown as a tooltip. */
		label: string;
		variant?: ButtonVariant;
		size?: ButtonSize;
		loading?: boolean;
		href?: string;
	};

	let { icon: Icon, label, variant = 'ghost', size = 'md', ...rest }: Props = $props();
	const iconSize = $derived({ sm: 15, md: 18, lg: 20 }[size]);
</script>

<Button {...rest as HTMLButtonAttributes} {variant} {size} iconOnly aria-label={label} title={label}>
	<Icon size={iconSize} aria-hidden="true" />
</Button>
