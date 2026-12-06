import { describe, expect, it } from 'vitest';
import { amountText, parseAmount } from './money.ts';

describe('parseAmount', () => {
	it('reads what a person types as minor units', () => {
		expect(parseAmount('68', 'usd')).toBe(6800);
		expect(parseAmount('68.5', 'usd')).toBe(6850);
		expect(parseAmount('68.05', 'usd')).toBe(6805);
		expect(parseAmount('.99', 'usd')).toBe(99);
		expect(parseAmount(' 1,299.00 ', 'usd')).toBe(129900);
		expect(parseAmount('0', 'usd')).toBe(0);
	});

	it('is exact where float arithmetic is not', () => {
		expect(parseAmount('0.29', 'usd')).toBe(29);
		expect(parseAmount('19.99', 'usd')).toBe(1999);
	});

	it('rejects more decimals than the currency has', () => {
		expect(parseAmount('1.005', 'usd')).toBeNull();
		expect(parseAmount('500.5', 'jpy')).toBeNull();
	});

	it('uses the currency\'s own decimal places', () => {
		expect(parseAmount('500', 'jpy')).toBe(500);
		expect(parseAmount('1.234', 'kwd')).toBe(1234);
	});

	it('rejects anything that is not an amount', () => {
		for (const bad of ['', '.', 'abc', '-5', '12.3.4', '$12', '1e3']) expect(parseAmount(bad, 'usd')).toBeNull();
	});
});

describe('amountText', () => {
	it('formats minor units for editing and round-trips', () => {
		expect(amountText(6850, 'usd')).toBe('68.50');
		expect(amountText(5, 'usd')).toBe('0.05');
		expect(amountText(500, 'jpy')).toBe('500');
		for (const cents of [0, 1, 29, 1999, 129900]) expect(parseAmount(amountText(cents, 'usd'), 'usd')).toBe(cents);
	});
});
