import { describe, expect, it } from 'vitest';
import type { Role, User } from '@shop/api';
import { isStaff, redirectFor, sectionsFor } from './access.ts';

const user = (role: Role): User => ({
	id: 'u1',
	firstName: 'Ada',
	lastName: 'Lovelace',
	email: 'ada@shop.test',
	role,
	avatarUrl: null,
	active: true,
	createdAt: '2026-01-01T00:00:00Z'
});
const at = (path: string) => new URL(path, 'http://localhost:5174');

describe('role gate', () => {
	it('lets admins and managers in and keeps customers out', () => {
		expect(isStaff('ADMIN')).toBe(true);
		expect(isStaff('MANAGER')).toBe(true);
		expect(isStaff('CUSTOMER')).toBe(false);
	});

	it('shows managers every section except Users', () => {
		const labels = sectionsFor('MANAGER').map((s) => s.label);
		expect(labels).toEqual(['Overview', 'Orders', 'Products', 'Categories', 'Page layout']);
		expect(sectionsFor('ADMIN').map((s) => s.label)).toContain('Users');
	});

	it('sends a manager who opens /users back to the overview', () => {
		expect(redirectFor(user('MANAGER'), at('/users'))).toBe('/');
		expect(redirectFor(user('ADMIN'), at('/users'))).toBeNull();
	});

	it('lets staff open nested pages of their sections', () => {
		expect(redirectFor(user('MANAGER'), at('/products/p1'))).toBeNull();
		expect(redirectFor(user('MANAGER'), at('/orders/o1'))).toBeNull();
	});
});

describe('route guard', () => {
	it('sends a signed-out visitor to login and remembers where they were going', () => {
		expect(redirectFor(null, at('/orders?status=PAID'))).toBe('/login?next=%2Forders%3Fstatus%3DPAID');
		expect(redirectFor(null, at('/'))).toBe('/login');
		expect(redirectFor(null, at('/login'))).toBeNull();
	});

	it('moves a signed-in user off the login page to the remembered page', () => {
		expect(redirectFor(user('ADMIN'), at('/login?next=%2Forders%2Fo1'))).toBe('/orders/o1');
		expect(redirectFor(user('ADMIN'), at('/login'))).toBe('/');
	});

	it('never follows a next link to another site', () => {
		expect(redirectFor(user('ADMIN'), at('/login?next=//evil.example'))).toBe('/');
		expect(redirectFor(user('ADMIN'), at('/login?next=https://evil.example'))).toBe('/');
		expect(redirectFor(user('ADMIN'), at('/login?next=/%5Cevil.example'))).toBe('/');
	});
});
