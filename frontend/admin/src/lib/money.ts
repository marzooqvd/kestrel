import { minorDigits } from '@shop/ui/format';

export function parseAmount(text: string, currency: string): number | null {
	const digits = minorDigits(currency);
	const pattern = digits ? new RegExp(`^(\\d*)(?:\\.(\\d{0,${digits}}))?$`) : /^(\d+)()$/;
	const match = pattern.exec(text.trim().replaceAll(',', ''));
	if (!match || (!match[1] && !match[2])) return null;
	const minor = Number(match[1] || 0) * 10 ** digits + Number((match[2] ?? '').padEnd(digits, '0') || 0);
	return Number.isSafeInteger(minor) ? minor : null;
}

export function amountText(minor: number, currency: string): string {
	const digits = minorDigits(currency);
	return (minor / 10 ** digits).toFixed(digits);
}
