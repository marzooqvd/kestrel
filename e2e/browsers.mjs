import assert from 'node:assert/strict';
import { mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { chromium, webkit } from 'playwright';
import { ADMIN, WEB, adminToken, call, check, finish, hist, newIp, register, signIn, tagClient } from './lib.mjs';

const shots = join(import.meta.dirname, 'screenshots/live');
mkdirSync(shots, { recursive: true });
const admin = await adminToken();
const product = (await call('GET', '/products?inStock=true&size=50')).data.content.find((p) => p.stock > 5);
const chrome = await chromium.launch({ channel: 'chrome' });
const signedIn = (page, email) => page.getByText(`Signed in as ${email}`).waitFor({ timeout: 15_000 });

async function cancelPending(token) {
  for (const o of (await call('GET', '/orders?size=50', { token })).data.content.filter((o) => o.status === 'PENDING_PAYMENT'))
    await call('PATCH', `/admin/orders/${o.id}/status`, { token: admin, body: { status: 'CANCELLED' } });
}

async function reloadRace(withLocks, rounds) {
  const u = await register('tabs');
  const ctx = await chrome.newContext();
  await tagClient(ctx, u.ip);
  if (!withLocks) await ctx.addInitScript(() => Object.defineProperty(Navigator.prototype, 'locks', { get: () => undefined }));
  const refreshes = [];
  ctx.on('response', (r) => r.url().endsWith('/api/auth/refresh') && refreshes.push(r.status()));
  const a = await ctx.newPage();
  await signIn(a, WEB, u.email, u.password);
  const b = await ctx.newPage();
  refreshes.length = 0;
  let lost = 0;
  for (let i = 0; i < rounds && !lost; i++) {
    await Promise.all([a, b].map((p) => p.goto(`${WEB}/account`)));
    const states = await Promise.all([a, b].map((p) => signedIn(p, u.email).then(() => true, () => false)));
    lost = states.filter((s) => !s).length;
  }
  await ctx.close();
  return { lost, refreshes };
}

async function measure(page, name, ready, notes) {
  await (ready ?? page.waitForLoadState('networkidle', { timeout: 15_000 }).catch(() => {}));
  await page.evaluate(async () => {
    for (let y = 0; y < document.body.scrollHeight; y += 500) {
      scrollTo(0, y);
      await new Promise((r) => setTimeout(r, 60));
    }
    scrollTo(0, 0);
  });
  await page.waitForTimeout(300);
  const m = await page.evaluate(() => {
    const w = document.documentElement.clientWidth;
    const label = (el) => `${el.tagName.toLowerCase()}.${String(el.className).trim().split(/\s+/).slice(0, 2).join('.')}`;
    const all = [...document.querySelectorAll('body *')];
    const offenders = all.filter((el) => el.getBoundingClientRect().right > w + 1 && el.getClientRects().length).slice(0, 4);
    const scrollers = all.filter((el) => !/^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName) && el.clientWidth > 1 && el.scrollWidth > el.clientWidth + 1 && /auto|scroll|hidden|clip/.test(getComputedStyle(el).overflowX));
    return {
      w,
      sw: document.documentElement.scrollWidth,
      offenders: offenders.map((el) => `${label(el)}→${Math.round(el.getBoundingClientRect().right)}px`),
      scrollers: scrollers.slice(0, 3).map((el) => `${label(el)} ${el.scrollWidth}/${el.clientWidth}`),
    };
  });
  await page.screenshot({ path: join(shots, `${name}.png`), fullPage: true });
  if (m.scrollers.length) notes.push(`${name}: ${m.scrollers.join(', ')}`);
  return m.sw > m.w ? `${name}: scrollWidth ${m.sw} > ${m.w} (${m.offenders.join(', ')})` : null;
}

try {
  await check('two tabs reloading at the same instant both stay signed in (Web Lock around refresh)', async () => {
    const locked = await reloadRace(true, 6);
    assert.equal(locked.lost, 0, `a tab was signed out; refresh responses ${hist(locked.refreshes)}`);
    assert.ok(locked.refreshes.every((s) => s === 200), `refresh responses ${hist(locked.refreshes)}`);
    const unlocked = await reloadRace(false, 6);
    return `with locks: refresh ${hist(locked.refreshes)}; control without navigator.locks: ${unlocked.lost} tab(s) signed out, refresh ${hist(unlocked.refreshes)}`;
  });

  const wk = await webkit.launch();
  await check('WebKit: a reload keeps the session through the Secure refresh cookie on http://localhost', async () => {
    const u = await register('webkit');
    const ctx = await wk.newContext({ viewport: { width: 1280, height: 900 } });
    await tagClient(ctx, u.ip);
    const pg = await ctx.newPage();
    await signIn(pg, WEB, u.email, u.password);
    const cookie = (await ctx.cookies()).find((c) => c.name === 'refresh_token');
    await pg.goto(`${WEB}/account`);
    const kept = await signedIn(pg, u.email).then(() => true, () => false);
    await ctx.close();
    assert.ok(cookie, 'WebKit stored no refresh_token cookie after login (Set-Cookie carries Secure over http://localhost)');
    assert.ok(kept, `session lost on reload; landed on ${pg.url()}`);
  });

  await check('WebKit: signed in, add to cart and reach Stripe Checkout', async () => {
    const u = await register('webkit');
    const ctx = await wk.newContext({ viewport: { width: 1280, height: 900 } });
    await tagClient(ctx, u.ip);
    const pg = await ctx.newPage();
    try {
      await pg.goto(`${WEB}/login?redirect=${encodeURIComponent(`/products/${product.slug}`)}`);
      await pg.getByLabel('Email').fill(u.email);
      await pg.getByLabel('Password').fill(u.password);
      await pg.locator('form').getByRole('button', { name: 'Sign in' }).click();
      await pg.waitForURL((url) => url.pathname === `/products/${product.slug}`);
      const added = pg.waitForResponse((r) => r.url().includes('/api/cart/items/') && r.request().method() === 'PUT');
      await pg.getByRole('button', { name: 'Add to cart' }).first().click();
      assert.equal((await added).status(), 200, 'signed-in cart write');
      await pg.getByRole('button', { name: 'Checkout' }).first().click();
      await pg.waitForURL(/checkout\.stripe\.com/, { timeout: 30_000, waitUntil: 'domcontentloaded' });
      return `${new URL(pg.url()).host}, client-side navigation only`;
    } finally {
      await cancelPending(u.token);
      await ctx.close();
    }
  });
  await wk.close();

  await check('responsive: website at 390px and admin at 768px have no horizontal overflow', async () => {
    const u = await register('responsive');
    await call('PUT', `/cart/items/${product.id}`, { token: u.token, ip: u.ip, body: { quantity: 1 } });
    const category = (await call('GET', '/categories')).data[0];
    const web = await chrome.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2, isMobile: true, hasTouch: true });
    await tagClient(web, u.ip);
    const pg = await web.newPage();
    await signIn(pg, WEB, u.email, u.password);
    const problems = [];
    const notes = [];
    for (const [name, path] of [['web-home', '/'], ['web-category', `/shop/${category.slug}`], ['web-product', `/products/${product.slug}`], ['web-cart', '/cart'], ['web-account', '/account']]) {
      await pg.goto(WEB + path);
      problems.push(await measure(pg, `${name}-390`, name === 'web-product' ? pg.locator('[data-block-type]').first().waitFor() : null, notes));
    }
    const order = (await call('GET', '/admin/orders?size=1', { token: admin })).data.content[0];
    const adm = await chrome.newContext({ viewport: { width: 768, height: 1024 } });
    await tagClient(adm, newIp());
    const apg = await adm.newPage();
    await signIn(apg, ADMIN, 'admin@shop.test', 'Admin123!');
    for (const [name, path] of [['admin-overview', '/'], ['admin-products', '/products'], ['admin-order', `/orders/${order.id}`]]) {
      await apg.goto(ADMIN + path);
      problems.push(await measure(apg, `${name}-768`, name === 'admin-order' ? apg.getByText('Shipping address').waitFor() : null, notes));
    }
    await Promise.all([web.close(), adm.close()]);
    assert.deepEqual(problems.filter(Boolean), []);
    return `8 screenshots in e2e/screenshots/live; clipped inner scrollers: ${notes.join('; ') || 'none'}`;
  });

  await check('with the API unreachable the website shows the branded "can’t reach the store" page', async () => {
    const ctx = await chrome.newContext({ viewport: { width: 1280, height: 800 } });
    await ctx.route(`${WEB}/api/**`, (r) => r.abort('connectionrefused'));
    const pg = await ctx.newPage();
    await pg.goto(WEB);
    await pg.getByText('We can’t reach the store right now').waitFor();
    assert.equal(await pg.title(), '503 · Kestrel');
    assert.equal(await pg.locator('.brand').innerText(), 'Kestrel');
    assert.equal(await pg.getByRole('heading', { level: 1 }).innerText(), 'Something went wrong');
    assert.ok(await pg.getByRole('link', { name: 'Try again' }).isVisible());
    await pg.screenshot({ path: join(shots, 'web-unreachable.png') });
    await ctx.close();
  });
} finally {
  await chrome.close();
}
finish('BROWSERS E2E');
