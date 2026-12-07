import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { payStripeCheckout } from './stripe.mjs';
import { ADMIN, WEB, adminToken, call, check, finish, login, newIp, register, signIn, tag, tagClient, until } from './lib.mjs';

const token = await adminToken();
const me = (await call('GET', '/me', { token })).data;
const catName = `E2E Cat ${tag}`;
const subName = `E2E Sub ${tag}`;
const prodName = `E2E Lamp ${tag}`;
const marker = `E2E product banner ${tag}`;
let cat, sub, product, imageUrl;

const browser = await chromium.launch({ channel: 'chrome' });
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
await tagClient(context, newIp());
const pg = await context.newPage();
const dialog = pg.getByRole('dialog');
const toast = (text) => pg.getByText(text).first().waitFor({ timeout: 15_000 });
async function clickFor(page, name, method) {
  const done = page.waitForResponse((r) => r.request().method() === method && r.url().includes('/admin-api/admin/'));
  await page.getByRole('button', { name, exact: true }).click();
  const res = await done;
  assert.ok(res.ok(), `${method} ${res.url()} answered ${res.status()}`);
}

async function storefrontBlocks(slug) {
  const web = await browser.newPage();
  await web.goto(`${WEB}/products/${slug}`);
  await web.locator('[data-block-type]').first().waitFor();
  const types = await web.locator('[data-block-type]').evaluateAll((els) => els.map((e) => e.dataset.blockType));
  const text = await web.locator('main').innerText();
  await web.close();
  return { types, text };
}

try {
  await signIn(pg, ADMIN, 'admin@shop.test', 'Admin123!');

  await check('admin creates a category and a subcategory in the UI', async () => {
    await pg.goto(`${ADMIN}/categories`);
    await pg.getByRole('button', { name: 'New category' }).click();
    await dialog.getByLabel('Name').fill(catName);
    await dialog.getByRole('button', { name: 'Create category' }).click();
    await pg.getByRole('button', { name: `Add a subcategory to ${catName}` }).click();
    await dialog.getByLabel('Name').fill(subName);
    await dialog.getByRole('button', { name: 'Create category' }).click();
    await pg.getByRole('list', { name: `Subcategories of ${catName}` }).getByText(subName).waitFor();
    cat = (await call('GET', '/admin/categories', { token })).data.find((c) => c.name === catName);
    sub = cat?.children.find((c) => c.name === subName);
    assert.ok(sub, 'subcategory is under the new category');
    return `${cat.slug} › ${sub.slug}`;
  });

  await check('admin creates a product in the subcategory with an uploaded PNG served by LocalStack', async () => {
    await pg.goto(`${ADMIN}/products/new`);
    await pg.getByLabel('Name').fill(prodName);
    await pg.getByLabel('Description').fill('Created by the admin e2e run.');
    await pg.getByLabel('Price').fill('25.00');
    await pg.getByLabel('Stock').fill('10');
    await pg.getByLabel('Category').selectOption({ label: `${catName} › ${subName}` });
    const png = await pg.screenshot({ clip: { x: 0, y: 0, width: 120, height: 120 } });
    await pg.locator('input[type=file]').setInputFiles({ name: 'e2e.png', mimeType: 'image/png', buffer: png });
    const img = pg.getByRole('img', { name: 'Image 1 of 1' });
    await img.waitFor();
    imageUrl = await img.getAttribute('src');
    assert.match(imageUrl, /^http:\/\/localhost:4567\/shop-media\/public\/products\//);
    await until('image renders', () => img.evaluate((i) => i.complete && i.naturalWidth > 0), 10_000, 250);
    const res = await fetch(imageUrl);
    assert.equal(res.status, 200);
    assert.equal(res.headers.get('content-type'), 'image/png');
    assert.deepEqual(Buffer.from(await res.arrayBuffer()), png, 'LocalStack serves the uploaded bytes');
    await pg.getByRole('button', { name: 'Create product' }).click();
    await pg.waitForURL(/\/products\/[0-9a-f-]{36}$/);
    product = (await call('GET', `/admin/products/${pg.url().split('/').pop()}`, { token })).data;
    assert.equal(product.categoryId, sub.id);
    assert.deepEqual(product.images, [imageUrl]);
    assert.equal(product.priceCents, 2500);
    assert.equal(product.stock, 10);
    assert.equal(product.subcategory?.id, sub.id);
    return imageUrl.replace(/.*shop-media\//, '');
  });

  await check('admin edits price and stock; the storefront shows the new values', async () => {
    await pg.getByLabel('Price').fill('31.50');
    await pg.getByLabel('Stock').fill('7');
    await clickFor(pg, 'Save product', 'PUT');
    const pub = (await call('GET', `/products/${product.slug}`)).data;
    assert.equal(pub.priceCents, 3150);
    assert.equal(pub.stock, 7);
    const web = await browser.newPage();
    await web.goto(`${WEB}/products/${product.slug}`);
    await web.getByText('$31.50').first().waitFor();
    await web.close();
  });

  await check('a product-level layout shows on its page only, and reset to global removes it', async () => {
    const global = (await call('GET', '/admin/settings/product-layout', { token })).data.blocks.map((b) => b.type);
    await pg.getByRole('tab', { name: 'Page layout' }).click();
    await pg.getByRole('button', { name: 'Customize for this product' }).click();
    await pg.getByRole('button', { name: 'Banner', exact: true }).click();
    await pg.getByRole('textbox', { name: 'Text', exact: true }).fill(marker);
    const rows = pg.locator('ol.blocks > li');
    for (let i = global.length; i > 0; i--) await rows.nth(i).getByRole('button', { name: /^Move .* up$/ }).click();
    await rows.nth(1).getByRole('button', { name: /^Move .* down$/ }).click();
    const expected = ['banner', global[1], global[0], ...global.slice(2)];
    await clickFor(pg, 'Save product', 'PUT');
    const saved = (await call('GET', `/admin/products/${product.id}`, { token })).data.layoutOverride;
    assert.deepEqual(saved.blocks.map((b) => b.type), expected);
    assert.equal(saved.blocks[0].props.text, marker);

    const own = await storefrontBlocks(product.slug);
    assert.deepEqual(own.types, expected, 'storefront renders the override in order');
    assert.ok(own.text.includes(marker), 'banner text on the product page');
    const other = (await call('GET', '/products?size=50')).data.content.find((p) => p.id !== product.id);
    const otherPage = await storefrontBlocks(other.slug);
    assert.ok(!otherPage.text.includes(marker), `${other.slug} keeps the global layout`);

    await pg.getByRole('tab', { name: 'Page layout · custom' }).click();
    await pg.getByRole('button', { name: 'Reset to global' }).click();
    await dialog.getByRole('button', { name: 'Reset to global' }).click();
    await clickFor(pg, 'Save product', 'PUT');
    assert.equal((await call('GET', `/admin/products/${product.id}`, { token })).data.layoutOverride, null);
    const reset = await storefrontBlocks(product.slug);
    assert.ok(!reset.text.includes(marker), 'banner gone after reset');
    assert.deepEqual(reset.types, otherPage.types, 'back on the global layout');
    return expected.join(' → ');
  });

  await check('deleting a non-empty category shows the 409 message', async () => {
    const api = await call('DELETE', `/admin/categories/${cat.id}`, { token });
    assert.equal(api.status, 409);
    assert.equal(api.data.code, 4004);
    const apiSub = await call('DELETE', `/admin/categories/${sub.id}`, { token });
    assert.equal(apiSub.status, 409, 'subcategory with a product is blocked too');
    await pg.goto(`${ADMIN}/categories`);
    await pg.getByRole('button', { name: `Delete ${catName}` }).click();
    await dialog.getByRole('button', { name: 'Delete category' }).click();
    await dialog.getByRole('alert').or(dialog.getByText(api.data.detail)).first().waitFor();
    assert.ok((await dialog.innerText()).includes(api.data.detail), `dialog shows "${api.data.detail}"`);
    await dialog.getByRole('button', { name: 'Cancel' }).click();
    return api.data.detail;
  });

  await check('manager has no Users nav, gets 403 on /admin/users, and can edit products', async () => {
    const mctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
    await tagClient(mctx, newIp());
    const mpg = await mctx.newPage();
    await signIn(mpg, ADMIN, 'manager@shop.test', 'Manager123!');
    const nav = await mpg.getByRole('navigation', { name: 'Admin sections' }).getByRole('link').allInnerTexts();
    assert.ok(nav.includes('Products') && !nav.includes('Users'), `nav: ${nav.join(', ')}`);
    await mpg.goto(`${ADMIN}/users`);
    await mpg.waitForURL((u) => u.pathname === '/');
    const manager = await login('manager@shop.test', 'Manager123!');
    assert.equal((await call('GET', '/admin/users', { token: manager.token })).status, 403);
    await mpg.goto(`${ADMIN}/products/${product.id}`);
    await mpg.getByLabel('Stock').fill('8');
    await clickFor(mpg, 'Save product', 'PUT');
    assert.equal((await call('GET', `/admin/products/${product.id}`, { token })).data.stock, 8);
    await mctx.close();
  });

  await check('admin creates a staff user, changes the role and deactivates them; no self-demotion', async () => {
    const staffEmail = `staff+${tag}@shop.test`;
    const staffName = `Staff ${tag}`;
    await pg.goto(`${ADMIN}/users`);
    await pg.getByRole('button', { name: 'New staff user' }).click();
    await dialog.getByLabel('First name').fill('Staff');
    await dialog.getByLabel('Last name').fill(tag);
    await dialog.getByLabel('Email').fill(staffEmail);
    await dialog.getByLabel('Password').fill('Staff123!');
    await dialog.getByRole('button', { name: 'Create user' }).click();
    await toast('Staff user created');
    const find = async (q) => (await call('GET', `/admin/users?q=${encodeURIComponent(q)}`, { token })).data.content.find((u) => u.email === q);
    assert.equal((await find(staffEmail)).role, 'MANAGER');
    const staffSession = await login(staffEmail, 'Staff123!');
    assert.equal(staffSession.status, 200, 'new staff user can sign in');

    await pg.getByLabel('Search users').fill(staffEmail);
    await pg.getByLabel('Search users').press('Enter');
    await pg.getByLabel(`Role for ${staffName}`).selectOption('ADMIN');
    await until('role saved', async () => (await find(staffEmail)).role === 'ADMIN', 10_000, 300);

    const staffAdmin = (await login(staffEmail, 'Staff123!')).token;
    const selfDemote = await call('PATCH', `/admin/users/${(await find(staffEmail)).id}`, { token: staffAdmin, body: { role: 'MANAGER' } });
    assert.ok(selfDemote.status >= 400 && selfDemote.status < 500, `self-demotion answered ${selfDemote.status}`);
    const adminDemote = await call('PATCH', `/admin/users/${me.id}`, { token, body: { role: 'CUSTOMER' } });
    if (adminDemote.status < 400) await call('PATCH', `/admin/users/${me.id}`, { token: staffAdmin, body: { role: 'ADMIN' } });
    assert.ok(adminDemote.status >= 400 && adminDemote.status < 500, `admin self-demotion answered ${adminDemote.status}`);
    const selfDeactivate = await call('PATCH', `/admin/users/${me.id}`, { token, body: { active: false } });
    if (selfDeactivate.status < 400) await call('PATCH', `/admin/users/${me.id}`, { token: staffAdmin, body: { active: true } });
    assert.ok(selfDeactivate.status >= 400 && selfDeactivate.status < 500, `admin self-deactivation answered ${selfDeactivate.status}`);
    assert.equal((await find('admin@shop.test')).role, 'ADMIN');

    await pg.getByLabel('Search users').fill('admin@shop.test');
    await pg.getByLabel('Search users').press('Enter');
    assert.ok(await pg.getByLabel(`Role for ${me.firstName} ${me.lastName}`).isDisabled(), 'own role select is disabled');

    await pg.getByLabel('Search users').fill(staffEmail);
    await pg.getByLabel('Search users').press('Enter');
    await pg.getByRole('switch', { name: `${staffName} can sign in` }).uncheck();
    await until('deactivated', async () => (await find(staffEmail)).active === false, 10_000, 300);
    const blocked = await login(staffEmail, 'Staff123!');
    assert.notEqual(blocked.status, 200, 'deactivated user cannot sign in');
    return `self-demotion ${selfDemote.status} (code ${selfDemote.data?.code}), deactivated login ${blocked.status} (code ${blocked.data?.code})`;
  });

  await check('a deactivated staff user loses their existing session', async () => {
    const email = `staff2+${tag}@shop.test`;
    assert.equal((await call('POST', '/admin/users', { token, body: { firstName: 'Staff', lastName: 'Two', email, password: 'Staff123!', role: 'MANAGER' } })).status, 201);
    const s = await login(email, 'Staff123!');
    await call('PATCH', `/admin/users/${s.data.user.id}`, { token, body: { active: false } });
    const refresh = await call('POST', '/auth/refresh', { cookie: s.cookie });
    const stats = await call('GET', '/admin/stats', { token: s.token });
    assert.equal(refresh.status, 401, `refresh with the deactivated user's cookie answered ${refresh.status}`);
    return `refresh 401; unexpired access token on /admin/stats answers ${stats.status}`;
  });

  await check('admin ships and delivers a paid order with the status buttons', async () => {
    const c = await register('admin-order');
    assert.equal((await call('PUT', `/cart/items/${product.id}`, { token: c.token, ip: c.ip, body: { quantity: 1 } })).status, 200);
    const co = await call('POST', '/checkout', { token: c.token, ip: c.ip });
    assert.equal(co.status, 200, JSON.stringify(co.data));
    const pay = await browser.newPage();
    await pay.goto(co.data.checkoutUrl, { waitUntil: 'domcontentloaded' });
    await payStripeCheckout(pay, c.email);
    await pay.close();
    await until('PAID', async () => (await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data.status === 'PAID');
    await pg.goto(`${ADMIN}/orders/${co.data.orderId}`);
    await clickFor(pg, 'Mark as shipped', 'PATCH');
    await clickFor(pg, 'Mark as delivered', 'PATCH');
    await pg.getByText('Order #').first().waitFor();
    assert.equal(await pg.getByRole('button', { name: /^Mark as/ }).count(), 0, 'no status buttons left');
    const o = (await call('GET', `/admin/orders/${co.data.orderId}`, { token })).data;
    assert.equal(o.status, 'DELIVERED');
    assert.deepEqual(o.allowedTransitions, []);
    assert.equal((await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data.status, 'DELIVERED');
    return `order #${o.number}`;
  });

  await check('cleanup: deleting the product and its emptied categories never 5xx', async () => {
    const del = await call('DELETE', `/admin/products/${product.id}`, { token });
    assert.equal(del.status, 204);
    const s = await call('DELETE', `/admin/categories/${sub.id}`, { token });
    const c = await call('DELETE', `/admin/categories/${cat.id}`, { token });
    assert.ok(s.status < 500 && c.status < 500, `sub ${s.status} ${JSON.stringify(s.data)}, cat ${c.status}`);
    return `subcategory ${s.status}${s.data?.code ? ` (${s.data.code})` : ''}, category ${c.status}`;
  });
} finally {
  await browser.close();
}
finish('ADMIN E2E');
