<script lang="ts">
	import type { ComponentProps } from 'svelte';
	import Modal from './Modal.svelte';

	type Props = Omit<ComponentProps<typeof Modal>, 'placement' | 'size'> & {
		side?: 'left' | 'right';
		size?: 'md' | 'lg';
	};

	let { open = $bindable(false), side = 'right', size = 'md', ...rest }: Props = $props();
</script>

<Modal bind:open placement={side} {size} {...rest} />
