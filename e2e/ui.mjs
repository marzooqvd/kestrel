import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { payStripeCheckout } from './stripe.mjs';
import { tagClient } from './lib.mjs';

const WEB = 'http://localhost:5173';
const ADMIN = 'http://localhost:5174';
const step = (msg) => console.log(`✓ ${msg}`);
const shot = (pg, name) => pg.screenshot({ path: `screenshots/${name}.png`, fullPage: true });

async function api(base, method, path, token, body) {
  const res = await fetch(base + path, {
    method,
    headers: { 'content-type': 'application/json', ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  return { status: res.status, data: text ? JSON.parse(text) : null };
}

const adminToken = (await api(ADMIN, 'POST', '/admin-api/auth/login', null, { email: 'admin@shop.test', password: 'Admin123!' })).data.accessToken;
const email = `ui+${Date.now()}@shop.test`;
assert.equal((await api(WEB, 'POST', '/api/auth/register', null, { firstName: 'Ui', lastName: 'Test', email, password: 'UiTest123!' })).status, 201);

const products = (await api(ADMIN, 'GET', '/admin-api/admin/products?active=true&size=100', adminToken)).data.content;
const product = products.find((p) => !p.layoutOverride && p.stock > 5);
const original = (await api(ADMIN, 'GET', '/admin-api/admin/settings/product-layout', adminToken)).data;
const marker = `E2E banner ${Date.now()}`;

const browser = await chromium.launch({ channel: 'chrome' });
try {
  const put = await api(ADMIN, 'PUT', '/admin-api/admin/settings/product-layout', adminToken, {
    blocks: [{ id: 'e2e', type: 'banner', width: 'full', props: { text: marker, tone: 'accent' } }, ...original.blocks],
  });
  assert.equal(put.status, 200, JSON.stringify(put.data));

  const adminContext = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  await tagClient(adminContext, '198.51.100.251');
  const admin = await adminContext.newPage();
  await admin.goto(`${ADMIN}/login`);
  await admin.getByLabel('Email').fill('admin@shop.test');
  await admin.getByLabel('Password').fill('Admin123!');
  await admin.locator('form').getByRole('button', { name: 'Sign in' }).click();
  await admin.waitForURL((u) => !u.pathname.startsWith('/login'));
  await admin.goto(`${ADMIN}/layout`);
  await admin.getByText(marker).first().waitFor();
  await shot(admin, 'admin-layout');
  step('admin signs in and sees the edited global layout in the editor preview');

  const webContext = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  await tagClient(webContext, '198.51.100.252');
  const web = await webContext.newPage();
  await web.goto(`${WEB}/login`);
  await web.getByLabel('Email').fill(email);
  await web.getByLabel('Password').fill('UiTest123!');
  await web.locator('form').getByRole('button', { name: 'Sign in' }).click();
  await web.waitForURL((u) => !u.pathname.startsWith('/login'));
  await web.goto(`${WEB}/account`);
  await web.reload();
  await web.getByText('Your name appears on orders and receipts.').waitFor();
  assert.ok(!new URL(web.url()).pathname.startsWith('/login'), 'session survives a reload');
  step('customer session survives a page reload through the refresh cookie');
  await web.goto(`${WEB}/account/cards`);
  await web.getByRole('button', { name: 'Add card' }).click();
  const address = web.frameLocator('iframe[src*="elements-inner-accessory-target"]').first();
  const card = web.frameLocator('iframe[src*="elements-inner-accessory-target"]').nth(1);
  await address.locator('#billingAddress-countryInput').selectOption('US');
  await address.locator('select[name="administrativeArea"]').selectOption('CA');
  await address.locator('#billingAddress-addressLine1Input').fill('1 Market St');
  await address.locator('#billingAddress-localityInput').fill('San Francisco');
  await address.locator('#billingAddress-postalCodeInput').fill('94105');
  await card.locator('#payment-numberInput').fill('4242424242424242');
  await card.locator('#payment-expiryInput').fill('12 / 34');
  await card.locator('#payment-cvcInput').fill('123');
  await web.getByRole('button', { name: 'Save card' }).click();
  await web.getByText('Visa •••• 4242').waitFor({ timeout: 30_000 });
  step('customer saves a card with billing details on the account page');

  await web.goto(`${WEB}/products/${product.slug}`);
  await web.getByText(marker).first().waitFor();
  await shot(web, 'website-product');
  step(`storefront renders the admin's layout on ${product.name}`);

  const stockBefore = (await api(WEB, 'GET', `/api/products/${product.slug}`)).data.stock;
  await web.getByRole('button', { name: 'Add to cart' }).first().click();
  await web.waitForTimeout(1000);
  await web.goto(`${WEB}/cart`);
  await web.getByText(product.name).first().waitFor();
  await web.getByRole('button', { name: 'Checkout' }).click();
  await web.waitForURL(/checkout\.stripe\.com/, { timeout: 30_000, waitUntil: 'domcontentloaded' });
  await payStripeCheckout(web, email, { savedCard: true });
  await web.waitForURL(/\/checkout\/success/, { waitUntil: 'domcontentloaded' });
  await web.getByText('Thank you for your order').waitFor({ timeout: 60_000 });
  await shot(web, 'website-success');
  const orderId = new URL(web.url()).searchParams.get('order');
  step('Stripe Checkout offers the saved card and the customer pays with it');

  await admin.goto(`${ADMIN}/orders/${orderId}`);
  await admin.getByRole('button', { name: 'Issue refund' }).click();
  assert.ok(await admin.getByLabel('Return items to stock').isChecked(), 'restock is ticked by default');
  await admin.getByRole('button', { name: /^Refund / }).click();
  await admin.getByText('Refund succeeded').first().waitFor({ timeout: 60_000 });
  const settled = (await api(ADMIN, 'GET', `/admin-api/admin/orders/${orderId}`, adminToken)).data;
  assert.equal(settled.status, 'REFUNDED');
  assert.equal((await api(WEB, 'GET', `/api/products/${product.slug}`)).data.stock, stockBefore, 'refund returned the item to stock');
  await admin.reload();
  await admin.getByText('Refunded').first().waitFor();
  await shot(admin, 'admin-order-refunded');
  step(`admin refunds order #${settled.number} from the dashboard; webhook settles it to REFUNDED and the item is back in stock`);
  console.log('\nUI E2E PASSED');
} finally {
  await api(ADMIN, 'PUT', '/admin-api/admin/settings/product-layout', adminToken, original);
  await browser.close();
}
