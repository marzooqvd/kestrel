<script lang="ts">
	import type { OrderStatus } from '@shop/api';
	import { Badge } from '@shop/ui';
	import { orderStatuses } from '#lib/orders.ts';

	let { status }: { status: OrderStatus } = $props();
	const meta = $derived(orderStatuses[status]);
</script>

<Badge tone={meta.tone} dot size="sm">{meta.label}</Badge>
