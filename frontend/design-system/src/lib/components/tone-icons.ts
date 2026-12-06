import CircleAlert from '@lucide/svelte/icons/circle-alert';
import CircleCheck from '@lucide/svelte/icons/circle-check';
import Info from '@lucide/svelte/icons/info';
import Sparkles from '@lucide/svelte/icons/sparkles';
import TriangleAlert from '@lucide/svelte/icons/triangle-alert';
import type { IconComponent, Tone } from '../types';

export const toneIcons: Record<Tone, IconComponent> = {
	neutral: Info,
	accent: Sparkles,
	success: CircleCheck,
	warning: TriangleAlert,
	danger: CircleAlert,
	info: Info
};
