import type { Component } from 'svelte';

export type IconComponent = Component<{ size?: number | string; class?: string; 'aria-hidden'?: boolean | 'true' | 'false' }>;

export type Tone = 'neutral' | 'accent' | 'success' | 'warning' | 'danger' | 'info';
