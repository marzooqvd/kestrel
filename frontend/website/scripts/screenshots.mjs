// Starts the website dev server, answers /api from fixtures (scripts/fixtures.mjs), drives the main pages in
// headless Chromium at 1440px and 390px, and writes screenshots/*.png. Fails on page errors, horizontal
// overflow, or a broken flow. Run with `pnpm --filter website screenshots`.
import assert from 'node:assert/strict';
import { mkdirSync, readFileSync } from 'node:fs';
import { chromium } from 'playwright';
import { createServer } from 'vite';
import { respond } from './fixtures.mjs';

const root = new URL('..', import.meta.url).pathname;
const outDir = new URL('../screenshots/', import.meta.url).pathname;
const samples = new URL('../../design-system/static/samples/', import.meta.url).pathname;
mkdirSync(outDir, { recursive: true });

// Port 0: the OS picks a free one, so parallel runs and other dev servers never collide.
const server = await createServer({ root, logLevel: 'error', server: { port: 0 } });
await server.listen();
const base = server.resolvedUrls.local[0].replace(/\/$/, '');

const viewports = {
	desktop: { width: 1440, height: 900 },
	mobile: { width: 390, height: 844 }
};

const browser = await chromium.launch();
const problems = [];

async function openPage(label, viewport, { signedIn }) {
	const context = await browser.newContext({ viewport, reducedMotion: 'reduce' });
	const calls = [];
	await context.route(
		(url) => url.pathname.startsWith('/api/'),
		async (route) => {
			const request = route.request();
			const url = new URL(request.url());
			const path = url.pathname.slice('/api'.length);
			calls.push({ method: request.method(), path, body: request.postDataJSON?.() ?? null });
			const { status, body } = respond(request.method(), path, url.searchParams, { signedIn });
			await route.fulfill({ status, contentType: 'application/json', body: body == null ? '' : JSON.stringify(body) });
		}
	);
	await context.route(
		(url) => url.pathname.startsWith('/fixture-images/'),
		(route) =>
			route.fulfill({
				contentType: 'image/svg+xml',
				body: readFileSync(samples + new URL(route.request().url()).pathname.split('/').pop())
			})
	);
	const page = await context.newPage();
	page.on('pageerror', (error) => problems.push(`${label}: ${error.message}`));
	page.on('console', (msg) => {
		// A guest's session restore is a 401 by design.
		if (msg.type() === 'error' && !/status of 401/.test(msg.text())) problems.push(`${label}: ${msg.text()}`);
	});
	return { page, calls, context };
}

async function settle(page) {
	await page.waitForLoadState('networkidle');
	// A full-page capture never scrolls, so lazy images below the fold would stay blank.
	await page.evaluate(async () => {
		const images = [...document.images];
		for (const img of images) img.loading = 'eager';
		await Promise.all(images.map((img) => img.decode().catch(() => {})));
		await document.fonts.ready;
	});
}

async function capture(page, label, name, { fullPage = true } = {}) {
	await settle(page);
	const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
	if (overflow > 0) problems.push(`${label} ${name}: page is ${overflow}px wider than the viewport`);
	await page.screenshot({ path: `${outDir}${label}-${name}.png`, fullPage });
}

try {
	for (const [label, viewport] of Object.entries(viewports)) {
		const mobile = label === 'mobile';
		const guest = await openPage(label, viewport, { signedIn: false });
		const page = guest.page;

		await page.goto(`${base}/`);
		await page.getByRole('heading', { name: 'New arrivals' }).waitFor();
		await capture(page, label, 'home');
		if (!mobile) {
			await page.getByRole('navigation', { name: 'Shop by category' }).getByRole('button', { name: 'Dining' }).click();
			await page.getByRole('link', { name: 'Shop all Dining' }).waitFor();
			await capture(page, label, 'mega-menu', { fullPage: false });
			await page.keyboard.press('Escape');
		}

		// Filter state comes from the URL: in-stock Dining under $70, cheapest first.
		await page.goto(`${base}/shop/dining?inStock=1&sort=price_asc&max=70`);
		await page.getByText(/^\d+ products?$/).waitFor();
		const names = await page.locator('main h3').allTextContents();
		assert.deepEqual(names, ['Ink Espresso Cup', 'Ink Glazed Mug', 'Sand Pitcher', 'Moss Pitcher', 'Hearth Stoneware Pitcher']);
		await capture(page, label, 'catalog');
		if (mobile) {
			await page.getByRole('button', { name: /Filters/ }).click();
			await page.waitForTimeout(400);
			assert.ok(await page.getByRole('dialog').getByRole('checkbox', { name: 'In stock only' }).isChecked());
			await capture(page, label, 'catalog-filters', { fullPage: false });
			await page.keyboard.press('Escape');
		} else {
			// Changing sort rewrites the URL, so the state is shareable and back/forward works.
			await page.getByRole('combobox', { name: 'Sort by' }).selectOption('name_asc');
			await page.waitForURL(/sort=name_asc/);
			await page.goBack();
			await page.waitForURL(/sort=price_asc/);
		}

		await page.goto(`${base}/products/hearth-stoneware-pitcher`);
		await page.getByRole('heading', { level: 1, name: 'Hearth Stoneware Pitcher' }).waitFor();
		await capture(page, label, 'product');
		await page.getByRole('button', { name: 'Add to cart' }).click();
		await page.getByRole('dialog', { name: 'Your cart' }).waitFor();
		await page.waitForTimeout(400);
		await capture(page, label, 'cart-drawer', { fullPage: false });

		await page.goto(`${base}/cart`);
		await page.getByRole('heading', { name: 'Order summary' }).waitFor();
		await capture(page, label, 'cart');

		// Checkout as a guest goes to sign in; signing in merges the guest cart into the server cart.
		await page.getByRole('button', { name: 'Checkout' }).click();
		await page.waitForURL(/\/login\?redirect=%2Fcart/);
		await capture(page, label, 'login');
		await page.getByLabel('Email').fill('customer@shop.test');
		await page.getByLabel('Password').fill('Customer123!');
		await page.getByRole('button', { name: 'Sign in' }).click();
		await page.waitForURL(`${base}/cart`);
		const merge = guest.calls.find((c) => c.path === '/cart/merge');
		assert.deepEqual(merge?.body, { items: [{ productId: 'p-1', quantity: 1 }] });
		await guest.context.close();

		const member = await openPage(label, viewport, { signedIn: true });
		await member.page.goto(`${base}/account`);
		await member.page.getByRole('heading', { name: 'Password' }).waitFor();
		await capture(member.page, label, 'account');
		if (mobile) {
			await member.page.getByRole('button', { name: 'Menu', exact: true }).click();
		} else {
			await member.page.getByRole('button', { name: /Account menu/ }).click();
		}
		await member.page.waitForTimeout(300);
		await capture(member.page, label, mobile ? 'menu' : 'account-menu', { fullPage: false });

		await member.page.goto(`${base}/account/orders/o-1037`);
		await member.page.getByRole('heading', { name: 'Order #1037' }).waitFor();
		await capture(member.page, label, 'order');
		await member.context.close();
	}
} catch (error) {
	problems.push(error.stack ?? String(error));
} finally {
	await browser.close();
	await server.close();
}

if (problems.length) {
	console.error(`Problems:\n${problems.join('\n')}`);
	process.exit(1);
}
console.log(`Screenshots written to ${outDir}`);
