<script lang="ts">
	let { title }: { title: string } = $props();
</script>

<h2 class="title">{title}</h2>

<style>
	.title {
		margin-bottom: var(--space-4);
		font-family: var(--font-display);
		font-optical-sizing: auto;
		font-size: var(--text-2xl);
		font-weight: 440;
		letter-spacing: var(--tracking-tight);
	}
</style>
