<script lang="ts">
	import '@shop/ui/styles.css';
	import { Toaster } from '@shop/ui';

	let { children } = $props();
</script>

{@render children()}
<Toaster />
