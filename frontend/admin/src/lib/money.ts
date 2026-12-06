// shortcut: assumes two-decimal currencies, which is every currency the product form offers; a
// zero-decimal currency (JPY) needs the divisor from Intl.NumberFormat, as formatMoney does.

/**
 * Parses what a person types in a price field, such as "68", "68.5" or "1,299.00", into integer
 * cents. String arithmetic, so "0.29" is 29 and never 28.999. Null when it isn't a valid amount.
 */
export function dollarsToCents(text: string): number | null {
	const match = /^(\d*)(?:\.(\d{0,2}))?$/.exec(text.trim().replaceAll(',', ''));
	if (!match || (!match[1] && !match[2])) return null;
	const cents = Number(match[1] || 0) * 100 + Number((match[2] ?? '').padEnd(2, '0'));
	return Number.isSafeInteger(cents) ? cents : null;
}

/** The editable text for an amount: 6850 is "68.50". */
export const centsToDollars = (cents: number) => (cents / 100).toFixed(2);
