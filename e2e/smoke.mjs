// End-to-end smoke run against the live stack: API on :8080, Stripe CLI forwarding webhooks.
// Pays a real Stripe Checkout (sandbox, card 4242) in headless Chromium, then refunds it from the admin API.
import assert from 'node:assert/strict';
import { chromium } from 'playwright';

const API = process.env.API ?? 'http://localhost:8080/api';
const step = (msg) => console.log(`✓ ${msg}`);

async function call(method, path, { token, body, cookie } = {}) {
  const res = await fetch(API + path, {
    method,
    headers: {
      ...(body ? { 'content-type': 'application/json' } : {}),
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      ...(cookie ? { cookie } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  const setCookie = res.headers.get('set-cookie');
  return { status: res.status, data, cookie: setCookie?.split(';')[0] ?? null };
}

async function until(label, fn, timeoutMs = 60_000) {
  const end = Date.now() + timeoutMs;
  for (;;) {
    const v = await fn();
    if (v) return v;
    if (Date.now() > end) throw new Error(`timed out waiting for ${label}`);
    await new Promise((r) => setTimeout(r, 1000));
  }
}

// Auth: register, refresh rotates, reusing a rotated token revokes the family.
const email = `smoke+${Date.now()}@shop.test`;
const reg = await call('POST', '/auth/register', { body: { firstName: 'Smoke', lastName: 'Test', email, password: 'Smoke123!' } });
assert.equal(reg.status, 201, JSON.stringify(reg.data));
assert.ok(reg.cookie?.startsWith('refresh_token='));
const r1 = await call('POST', '/auth/refresh', { cookie: reg.cookie });
assert.equal(r1.status, 200);
assert.notEqual(r1.cookie, reg.cookie);
assert.equal((await call('POST', '/auth/refresh', { cookie: reg.cookie })).status, 401, 'rotated token must be rejected');
assert.equal((await call('POST', '/auth/refresh', { cookie: r1.cookie })).status, 401, 'family must be revoked after reuse');
step('register, refresh rotation, reuse detection');
const login = await call('POST', '/auth/login', { body: { email, password: 'Smoke123!' } });
assert.equal(login.status, 200);
const token = login.data.accessToken;
assert.equal((await call('GET', '/admin/stats', { token })).status, 403);
step('login; customer gets 403 on admin');

// Catalog: categories, filter + sort.
const cats = (await call('GET', '/categories')).data;
assert.ok(cats.length > 0 && cats[0].children.length > 0, 'seeded category tree');
const sub = cats[0].children[0];
const page = (await call('GET', `/products?category=${cats[0].slug}&sort=price_asc&size=100`)).data;
assert.ok(page.content.length > 0);
const prices = page.content.map((p) => p.priceCents);
assert.deepEqual(prices, [...prices].sort((a, b) => a - b), 'price_asc sorted');
assert.ok(page.content.every((p) => p.category.slug === cats[0].slug));
const subPage = (await call('GET', `/products?subcategory=${sub.slug}`)).data;
assert.ok(subPage.content.every((p) => p.subcategory?.slug === sub.slug));
const word = page.content[0].name.split(' ')[0];
const kw = (await call('GET', `/products?q=${encodeURIComponent(word.toLowerCase())}`)).data;
assert.ok(kw.content.some((p) => p.id === page.content[0].id), 'keyword search finds product');
const product = page.content.find((p) => p.stock > 5) ?? page.content[0];
const detail = (await call('GET', `/products/${product.slug}`)).data;
assert.ok(detail.layout.blocks.length > 0, 'resolved layout');
step(`catalog filter/sort/search (${page.totalElements} products in ${cats[0].name})`);

// Wishlist and cart.
assert.equal((await call('PUT', `/wishlist/${product.id}`, { token })).status, 204);
assert.ok((await call('GET', '/wishlist', { token })).data.some((p) => p.id === product.id));
const cart = (await call('PUT', `/cart/items/${product.id}`, { token, body: { quantity: 2 } })).data;
assert.equal(cart.itemCount, 2);
assert.equal(cart.subtotalCents, product.priceCents * 2);
step('wishlist and cart');

// Checkout: pay the real Stripe-hosted page.
const co = await call('POST', '/checkout', { token });
assert.equal(co.status, 200, JSON.stringify(co.data));
assert.match(co.data.checkoutUrl, /^https:\/\/checkout\.stripe\.com\//);
const browser = await chromium.launch();
const pg = await browser.newPage();
await pg.goto(co.data.checkoutUrl);
// Saved-card accordions differ per account; pick the card form when shown.
const cardTab = pg.locator('[data-testid="card-accordion-item-button"]');
if (await cardTab.isVisible().catch(() => false)) await cardTab.click();
await pg.fill('#cardNumber', '4242424242424242');
await pg.fill('#cardExpiry', '12 / 34');
await pg.fill('#cardCvc', '123');
await pg.fill('#billingName', 'Smoke Test');
if (await pg.locator('#shippingName').isVisible().catch(() => false)) await pg.fill('#shippingName', 'Smoke Test');
await pg.selectOption('#shippingCountry', 'US').catch(() => {});
await pg.fill('#shippingAddressLine1', '1 Market St');
await pg.fill('#shippingLocality', 'San Francisco');
await pg.fill('#shippingPostalCode', '94105');
await pg.selectOption('#shippingAdministrativeArea', 'CA').catch(() => {});
await pg.locator('[data-testid="hosted-payment-submit-button"]').click();
await pg.waitForURL(/\/checkout\/success/, { timeout: 60_000 }).catch(async (e) => {
  await pg.screenshot({ path: 'checkout-failure.png', fullPage: true });
  throw e;
});
await browser.close();
step('paid Stripe Checkout in headless Chromium');

const paid = await until('order PAID via webhook', async () => {
  const o = (await call('GET', `/orders/${co.data.orderId}`, { token })).data;
  return o.status === 'PAID' ? o : null;
});
assert.ok(paid.shippingAddress?.line1, 'shipping address captured');
assert.equal((await call('GET', '/cart', { token })).data.itemCount, 0, 'cart cleared');
const after = (await call('GET', `/products/${product.slug}`)).data;
assert.equal(after.stock, detail.stock - 2, 'stock decremented');
step(`order #${paid.number} PAID by webhook; cart cleared; stock ${detail.stock} → ${after.stock}`);

// Refunds from the admin side, settled by webhook.
const admin = (await call('POST', '/auth/login', { body: { email: 'admin@shop.test', password: 'Admin123!' } })).data.accessToken;
const part = Math.floor(paid.totalCents / 2);
const rf1 = await call('POST', `/admin/orders/${paid.id}/refunds`, { token: admin, body: { amountCents: part, reason: 'smoke partial' } });
assert.equal(rf1.status, 201, JSON.stringify(rf1.data));
await until('PARTIALLY_REFUNDED', async () => (await call('GET', `/admin/orders/${paid.id}`, { token: admin })).data.status === 'PARTIALLY_REFUNDED');
const over = await call('POST', `/admin/orders/${paid.id}/refunds`, { token: admin, body: { amountCents: paid.totalCents, reason: 'too much' } });
assert.equal(over.status, 409, 'over-refund rejected');
await call('POST', `/admin/orders/${paid.id}/refunds`, { token: admin, body: { amountCents: paid.totalCents - part, reason: 'smoke rest' } });
const done = await until('REFUNDED', async () => {
  const o = (await call('GET', `/admin/orders/${paid.id}`, { token: admin })).data;
  return o.status === 'REFUNDED' ? o : null;
});
assert.equal(done.refundedCents, paid.totalCents);
step('partial then full refund settled by webhook; over-refund rejected');
console.log('\nSMOKE PASSED');
