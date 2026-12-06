import { describe, expect, it } from 'vitest';
import { centsToDollars, dollarsToCents } from './money.ts';

describe('dollars to cents', () => {
	it('parses whole and fractional dollar amounts', () => {
		expect(dollarsToCents('68')).toBe(6800);
		expect(dollarsToCents('68.5')).toBe(6850);
		expect(dollarsToCents('68.05')).toBe(6805);
		expect(dollarsToCents('.99')).toBe(99);
		expect(dollarsToCents(' 1,299.00 ')).toBe(129900);
		expect(dollarsToCents('0')).toBe(0);
	});

	it('is exact where float math is not', () => {
		expect(dollarsToCents('0.29')).toBe(29); // 0.29 * 100 is 28.999999999999996
		expect(dollarsToCents('1.005')).toBeNull(); // more than two decimals is a typo, not a rounding job
		expect(dollarsToCents('19.99')).toBe(1999);
	});

	it('rejects text that is not an amount', () => {
		for (const bad of ['', '.', 'abc', '-5', '12.3.4', '$12', '1e3']) expect(dollarsToCents(bad)).toBeNull();
	});
});

describe('cents to dollars', () => {
	it('formats cents as editable dollars and round-trips', () => {
		expect(centsToDollars(6850)).toBe('68.50');
		expect(centsToDollars(5)).toBe('0.05');
		for (const cents of [0, 1, 29, 1999, 129900]) expect(dollarsToCents(centsToDollars(cents))).toBe(cents);
	});
});
