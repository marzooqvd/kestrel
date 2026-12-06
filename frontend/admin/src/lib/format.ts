const dateFormat = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
const dateTimeFormat = new Intl.DateTimeFormat('en-US', {
	month: 'short',
	day: 'numeric',
	year: 'numeric',
	hour: 'numeric',
	minute: '2-digit'
});

export const formatDate = (iso: string) => dateFormat.format(new Date(iso));
export const formatDateTime = (iso: string) => dateTimeFormat.format(new Date(iso));

/** The symbol a currency is written with, such as "$" for usd or "€" for eur. */
export const currencySymbol = (currency: string) =>
	new Intl.NumberFormat('en-US', { style: 'currency', currency: currency.toUpperCase() })
		.formatToParts(0)
		.find((part) => part.type === 'currency')?.value ?? currency.toUpperCase();
