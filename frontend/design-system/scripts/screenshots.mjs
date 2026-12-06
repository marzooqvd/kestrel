// Starts the showcase dev server, loads it in headless Chromium and writes screenshots/*.png.
// Run with `pnpm screenshots` from frontend/design-system.
import { mkdirSync } from 'node:fs';
import { chromium } from 'playwright';
import { createServer } from 'vite';

const outDir = new URL('../screenshots/', import.meta.url).pathname;
mkdirSync(outDir, { recursive: true });

const server = await createServer({ root: new URL('..', import.meta.url).pathname, server: { port: 5199, strictPort: true } });
await server.listen();
const url = 'http://localhost:5199/';

const viewports = {
	desktop: { width: 1440, height: 900 },
	mobile: { width: 390, height: 844 }
};

const browser = await chromium.launch();
const problems = [];
try {
	for (const [name, viewport] of Object.entries(viewports)) {
		const page = await browser.newPage({ viewport, reducedMotion: 'reduce' });
		page.on('pageerror', (error) => problems.push(`${name}: ${error.message}`));
		page.on('console', (msg) => msg.type() === 'error' && problems.push(`${name}: ${msg.text()}`));
		await page.goto(url, { waitUntil: 'networkidle' });
		// A full-page capture never scrolls, so lazy images below the fold would stay blank.
		await page.evaluate(async () => {
			const images = [...document.images];
			for (const img of images) img.loading = 'eager';
			await Promise.all(images.map((img) => img.decode().catch(() => {})));
			await document.fonts.ready;
		});
		const overflow = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth);
		if (overflow > 0) problems.push(`${name}: page is ${overflow}px wider than the viewport`);

		await page.screenshot({ path: `${outDir}${name}-full.png`, fullPage: true });
		// Sticky elements would otherwise float over, or drift within, the element capture.
		const unstick = await page.addStyleTag({ content: '.topbar, .buybox { position: static !important; }' });
		await page.locator('#product-page').screenshot({ path: `${outDir}${name}-product-layout.png` });
		await unstick.evaluate((el) => el.remove());

		await page.getByRole('button', { name: name === 'desktop' ? 'Open modal' : 'Open drawer' }).click();
		await page.waitForTimeout(400);
		await page.screenshot({ path: `${outDir}${name}-${name === 'desktop' ? 'modal' : 'drawer'}.png` });
		await page.close();
	}
} finally {
	await browser.close();
	await server.close();
}

if (problems.length) {
	console.error(`Page errors:\n${problems.join('\n')}`);
	process.exit(1);
}
console.log(`Screenshots written to ${outDir}`);
