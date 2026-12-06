/**
 * Formats integer minor units in a currency, such as (129900, 'usd') to "$1,299.00".
 * The divisor comes from the currency itself, so zero-decimal currencies like JPY stay correct.
 */
export function formatMoney(cents: number, currency: string, locale?: string): string {
	const format = new Intl.NumberFormat(locale, { style: 'currency', currency: currency.toUpperCase() });
	const digits = format.resolvedOptions().maximumFractionDigits ?? 2;
	return format.format(cents / 10 ** digits);
}
