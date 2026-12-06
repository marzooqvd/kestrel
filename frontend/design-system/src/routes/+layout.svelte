<script lang="ts">
	import '../lib/styles/index.css';
	import { Toaster } from '../lib';

	let { children } = $props();
</script>

<svelte:head>
	<title>Kestrel UI</title>
</svelte:head>

{@render children()}
<Toaster />
