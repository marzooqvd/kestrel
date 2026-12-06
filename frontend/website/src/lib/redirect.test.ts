import { expect, it } from 'vitest';
import { loginHref, safeRedirect } from './redirect';

it('follows only redirects to paths on this site', () => {
	expect(safeRedirect('/cart?x=1')).toBe('/cart?x=1');
	expect(safeRedirect(new URL(loginHref('/account/orders?page=2'), 'http://shop.test').searchParams.get('redirect'))).toBe(
		'/account/orders?page=2'
	);
	for (const bad of ['https://evil.test', '//evil.test', '/\\evil.test', 'javascript:alert(1)', '', null]) {
		expect(safeRedirect(bad)).toBe('/');
	}
});
