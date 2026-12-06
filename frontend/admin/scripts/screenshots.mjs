// Starts the admin dev server, drives it in headless Chromium against the fixture API and writes
// screenshots/*.png at 1440px (desktop-*) and 768px (tablet-*). Run with `pnpm --filter admin screenshots`,
// or name shots to take only those: `pnpm --filter admin screenshots products layout`.
import { mkdirSync } from 'node:fs';
import { chromium } from 'playwright';
import { createServer } from 'vite';
import { createFixtureApi, serveSample } from './fixtures.mjs';

const root = new URL('..', import.meta.url).pathname;
const outDir = new URL('../screenshots/', import.meta.url).pathname;
mkdirSync(outDir, { recursive: true });

const server = await createServer({ root, server: { port: 5198, strictPort: true }, logLevel: 'warn' });
await server.listen();
const base = 'http://localhost:5198';

const viewports = {
	desktop: { width: 1440, height: 900 },
	tablet: { width: 768, height: 1024 }
};

async function signIn(page, email, password) {
	await page.goto(`${base}/login`);
	await page.getByLabel('Email').fill(email);
	await page.getByLabel('Password').fill(password);
	await page.getByRole('button', { name: 'Sign in' }).click();
}

/** Each shot leaves the page in the state to capture. `modal` captures the viewport only. */
const shots = [
	{ name: 'login', signedOut: true, run: (page) => page.goto(`${base}/login`) },
	{
		name: 'login-no-access',
		signedOut: true,
		desktopOnly: true,
		run: async (page) => {
			await signIn(page, 'customer@shop.test', 'Customer123!');
			await page.getByText('This account has no admin access').waitFor();
		}
	},
	{ name: 'overview', run: (page) => page.goto(`${base}/`) },
	{
		name: 'overview-user-menu',
		desktopOnly: true,
		modal: true,
		run: async (page) => {
			await page.goto(`${base}/`);
			await page.getByRole('button', { name: /Account menu/ }).click();
		}
	},
	{ name: 'products', run: (page) => page.goto(`${base}/products`) },
	{ name: 'product-edit', run: (page) => page.goto(`${base}/products/p-1`) },
	{
		name: 'product-layout',
		run: async (page) => {
			await page.goto(`${base}/products/p-1`);
			await page.getByRole('tab', { name: 'Page layout' }).click();
			await page.getByRole('button', { name: 'Customize for this product' }).click();
		}
	},
	{
		name: 'layout',
		run: async (page) => {
			// Adding a block selects it, which opens its settings and outlines it in the preview.
			await page.goto(`${base}/layout`);
			await page.getByRole('button', { name: 'Rich text' }).click();
		}
	},
	{ name: 'categories', run: (page) => page.goto(`${base}/categories`) },
	{
		name: 'categories-delete-blocked',
		desktopOnly: true,
		modal: true,
		expectedError: 'status of 409 (Conflict)',
		run: async (page) => {
			await page.goto(`${base}/categories`);
			await page.getByRole('button', { name: 'Delete Kitchen' }).click();
			await page.getByRole('button', { name: 'Delete category' }).click();
			await page.getByText('still has subcategories').waitFor();
		}
	},
	{ name: 'orders', run: (page) => page.goto(`${base}/orders`) },
	{ name: 'order-detail', run: (page) => page.goto(`${base}/orders/o-1041`) },
	{
		name: 'order-refund',
		modal: true,
		run: async (page) => {
			await page.goto(`${base}/orders/o-1037`);
			await page.getByRole('button', { name: 'Issue refund' }).click();
			await page.getByRole('dialog').waitFor();
		}
	},
	{
		name: 'order-refund-pending',
		desktopOnly: true,
		run: async (page) => {
			await page.goto(`${base}/orders/o-1041`);
			await page.getByRole('button', { name: 'Issue refund' }).click();
			await page.getByLabel('Amount').fill('24');
			await page.getByLabel('Reason').fill('Mug arrived chipped');
			await page.getByRole('button', { name: 'Refund $24.00' }).click();
			await page.getByText('Waiting for Stripe to confirm').waitFor();
		}
	},
	{ name: 'users', run: (page) => page.goto(`${base}/users`) }
];

const only = process.argv.slice(2);
const browser = await chromium.launch();
const problems = [];
try {
	for (const [viewportName, viewport] of Object.entries(viewports)) {
		const context = await browser.newContext({ viewport, reducedMotion: 'reduce' });
		await context.route('**/admin-api/**', createFixtureApi());
		await context.route('**/shop-media/**', serveSample);
		const page = await context.newPage();
		page.on('pageerror', (error) => problems.push(`${viewportName}: ${error.message}`));
		let expectedError = null;
		page.on('console', (msg) => {
			if (msg.type() === 'error' && !(expectedError && msg.text().includes(expectedError))) problems.push(`${viewportName}: ${msg.text()}`);
		});

		let signedIn = false;
		for (const shot of shots) {
			if (shot.desktopOnly && viewportName !== 'desktop') continue;
			if (only.length && !only.includes(shot.name)) continue;
			expectedError = shot.expectedError ?? null;
			if (!shot.signedOut && !signedIn) {
				await signIn(page, 'admin@shop.test', 'Admin123!');
				await page.waitForURL(`${base}/`);
				signedIn = true;
			}
			await shot.run(page);
			await page.waitForLoadState('networkidle');
			await page.evaluate(async () => {
				for (const img of document.images) img.loading = 'eager';
				await Promise.all([...document.images].map((img) => img.decode().catch(() => {})));
				await document.fonts.ready;
			});
			await page.waitForTimeout(250);
			const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
			if (overflow > 0) problems.push(`${viewportName}/${shot.name}: page is ${overflow}px wider than the viewport`);
			await page.screenshot({ path: `${outDir}${viewportName}-${shot.name}.png`, fullPage: !shot.modal });
			console.log(`  ${viewportName}-${shot.name}.png`);
		}
		await context.close();
	}
} finally {
	await browser.close();
	await server.close();
}

if (problems.length) {
	console.error(`Problems:\n${problems.join('\n')}`);
	process.exit(1);
}
console.log(`Screenshots written to ${outDir}`);
