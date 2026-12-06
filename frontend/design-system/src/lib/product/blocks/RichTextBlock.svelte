<script lang="ts">
	import BlockTitle from './BlockTitle.svelte';
	import type { BlockComponentProps } from '../types';

	let { props }: BlockComponentProps<'richText'> = $props();
</script>

<section>
	{#if props.title}<BlockTitle title={props.title} />{/if}
	<p class="text">{props.body}</p>
</section>

<style>
	.text {
		max-width: 68ch;
		color: var(--color-text-muted);
		line-height: var(--leading-relaxed);
		white-space: pre-line;
	}
</style>
