<script lang="ts">
	import { Input } from '@shop/ui';
	import Search from '@lucide/svelte/icons/search';

	type Props = { value: string; label: string; placeholder?: string; onsearch: (value: string) => void };
	let { value, label, placeholder = label, onsearch }: Props = $props();

	// Seeded once from the URL; afterwards the person's typing leads and the URL follows.
	// svelte-ignore state_referenced_locally
	let text = $state(value);
	let timer: ReturnType<typeof setTimeout>;

	function oninput() {
		clearTimeout(timer);
		timer = setTimeout(() => onsearch(text.trim()), 250);
	}
</script>

<div class="search">
	<Input type="search" bind:value={text} {oninput} aria-label={label} {placeholder} size="sm">
		{#snippet leading()}<Search size={15} aria-hidden="true" />{/snippet}
	</Input>
</div>

<style>
	.search {
		flex: 1 1 16rem;
		max-width: 22rem;
	}
</style>
