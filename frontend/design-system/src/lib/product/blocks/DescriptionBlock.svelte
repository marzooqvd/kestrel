<script lang="ts">
	import BlockTitle from './BlockTitle.svelte';
	import type { BlockComponentProps } from '../types';

	let { props, ctx }: BlockComponentProps<'description'> = $props();
</script>

<section class="prose">
	<BlockTitle title={props.title || 'Description'} />
	<p class="text">{ctx.product.description}</p>
</section>

<style>
	.text {
		max-width: 68ch;
		color: var(--color-text-muted);
		font-size: var(--text-lg);
		line-height: var(--leading-relaxed);
		white-space: pre-line;
	}
</style>
