<script lang="ts">
	import type { OrderStatus } from '@shop/api';
	import { Badge } from '@shop/ui';
	import { statusMeta } from '#lib/orders.ts';

	let { status }: { status: OrderStatus } = $props();
	const meta = $derived(statusMeta[status]);
</script>

<Badge tone={meta.tone} dot>{meta.label}</Badge>
