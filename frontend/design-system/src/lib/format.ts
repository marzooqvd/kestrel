/**
 * Formats integer minor units in a currency, such as (129900, 'usd') to "$1,299.00".
 * The divisor comes from the currency itself, so zero-decimal currencies like JPY stay correct.
 */
export function minorDigits(currency: string): number {
	return new Intl.NumberFormat('en', { style: 'currency', currency: currency.toUpperCase() }).resolvedOptions().maximumFractionDigits ?? 2;
}

export function formatMoney(cents: number, currency: string, locale?: string): string {
	const format = new Intl.NumberFormat(locale, { style: 'currency', currency: currency.toUpperCase() });
	return format.format(cents / 10 ** minorDigits(currency));
}
