export function minorDigits(currency: string): number {
	return new Intl.NumberFormat('en', { style: 'currency', currency: currency.toUpperCase() }).resolvedOptions().maximumFractionDigits ?? 2;
}

export function formatMoney(cents: number, currency: string, locale?: string): string {
	const format = new Intl.NumberFormat(locale, { style: 'currency', currency: currency.toUpperCase() });
	return format.format(cents / 10 ** minorDigits(currency));
}
