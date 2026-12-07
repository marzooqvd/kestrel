import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { chromium } from 'playwright';
import { WEB, adminToken, call, check, finish, localstack, login, register, signIn, sql, stripe, tag, tagClient, until } from './lib.mjs';

const admin = await adminToken();
const u = await register('account');
const fresh = async () => (u.token = (await login(u.email, u.password, u.ip)).token);
const products = (await call('GET', '/products?inStock=true&size=50')).data.content.filter((p) => p.stock > 3);
const [wished, carted] = products;
let avatarUrl, exportUrl, order, customerId;

const browser = await chromium.launch({ channel: 'chrome' });
const context = await browser.newContext({ viewport: { width: 1280, height: 900 } });
await tagClient(context, u.ip);
const pg = await context.newPage();
const png = (x) => pg.screenshot({ clip: { x, y: 0, width: 96, height: 96 } });
const status = async (url) => (await fetch(url)).status;
const dataRequest = (type) => sql(`select status from data_requests where user_id = '${u.user.id}' and type = '${type}' order by created_at desc limit 1`);

async function deleteAccountInUi() {
  await pg.goto(`${WEB}/account/privacy`);
  const deleteButton = pg.getByRole('button', { name: 'Delete my account' });
  await deleteButton.or(pg.getByLabel('Password')).first().waitFor();
  if (!(await deleteButton.isVisible())) {
    await signIn(pg, WEB, u.email, u.password);
    await pg.goto(`${WEB}/account/privacy`);
  }
  await pg.getByRole('button', { name: 'Delete my account' }).click();
  await pg.getByRole('dialog').getByRole('button', { name: 'Delete account' }).click();
  await pg.getByText('Your account is being deleted').first().waitFor();
}

try {
  await signIn(pg, WEB, u.email, u.password);

  await check('avatar upload shows under public/avatars/<userId>/ and a replaced avatar 404s', async () => {
    await pg.goto(`${WEB}/account`);
    await pg.getByText('Your name appears on orders and receipts.').waitFor();
    const avatarPut = () => pg.waitForResponse((r) => r.url().endsWith('/api/me/avatar') && r.request().method() === 'PUT');
    let put = avatarPut();
    await pg.locator('input[type=file]').setInputFiles({ name: 'one.png', mimeType: 'image/png', buffer: await png(0) });
    assert.equal((await put).status(), 200);
    const first = (await call('GET', '/me', { token: await fresh() })).data.avatarUrl;
    assert.ok(first.includes(`/public/avatars/${u.user.id}/`), first);
    const img = pg.locator(`img[src="${first}"]`).first();
    await img.waitFor();
    await until('avatar renders', () => img.evaluate((i) => i.complete && i.naturalWidth > 0), 10_000, 250);

    put = avatarPut();
    await pg.locator('input[type=file]').setInputFiles({ name: 'two.png', mimeType: 'image/png', buffer: await png(200) });
    assert.equal((await put).status(), 200);
    avatarUrl = (await call('GET', '/me', { token: u.token })).data.avatarUrl;
    assert.notEqual(avatarUrl, first);
    assert.ok(avatarUrl.includes(`/public/avatars/${u.user.id}/`), avatarUrl);
    await pg.locator(`img[src="${avatarUrl}"]`).first().waitFor();
    assert.equal(await status(avatarUrl), 200);
    await until('old avatar 404', async () => (await status(first)) === 404, 10_000, 500);
    return avatarUrl.replace(/.*shop-media\//, '');
  });

  await check('password change: the new password signs in and the old one fails', async () => {
    const next = 'Changed123!';
    await pg.getByLabel('Current password').fill(u.password);
    await pg.getByLabel('New password', { exact: true }).fill(next);
    await pg.getByLabel('Confirm new password').fill(next);
    const done = pg.waitForResponse((r) => r.url().endsWith('/api/me/password'));
    await pg.getByRole('button', { name: 'Change password' }).click();
    assert.equal((await done).status(), 204);
    const old = await login(u.email, u.password, u.ip);
    assert.equal(old.status, 401, `old password answered ${old.status}`);
    u.password = next;
    assert.equal((await login(u.email, u.password, u.ip)).status, 200);
  });

  await check('saved card: deleting it in the UI detaches it in Stripe; another customer\'s card id is 404', async () => {
    await pg.goto(`${WEB}/account/cards`);
    await pg.getByRole('button', { name: 'Add card' }).click();
    const address = pg.frameLocator('iframe[src*="elements-inner-accessory-target"]').first();
    const card = pg.frameLocator('iframe[src*="elements-inner-accessory-target"]').nth(1);
    await address.locator('#billingAddress-countryInput').selectOption('US');
    await address.locator('select[name="administrativeArea"]').selectOption('CA');
    await address.locator('#billingAddress-addressLine1Input').fill('1 Market St');
    await address.locator('#billingAddress-localityInput').fill('San Francisco');
    await address.locator('#billingAddress-postalCodeInput').fill('94105');
    await card.locator('#payment-numberInput').fill('4242424242424242');
    await card.locator('#payment-expiryInput').fill('12 / 34');
    await card.locator('#payment-cvcInput').fill('123');
    await pg.getByRole('button', { name: 'Save card' }).click();
    await pg.getByText('Visa •••• 4242').waitFor({ timeout: 30_000 });
    const [saved] = (await call('GET', '/me/cards', { token: await fresh() })).data;
    customerId = stripe('payment_methods', 'retrieve', saved.id).customer;
    assert.match(customerId, /^cus_/);

    await pg.getByRole('button', { name: 'Remove Visa ending in 4242' }).click();
    const removed = pg.waitForResponse((r) => r.url().includes('/api/me/cards/') && r.request().method() === 'DELETE');
    await pg.getByRole('dialog').getByRole('button', { name: 'Remove card' }).click();
    assert.equal((await removed).status(), 204);
    await pg.getByText('No saved cards').waitFor();
    assert.deepEqual((await call('GET', '/me/cards', { token: u.token })).data, []);
    assert.ok(!stripe('payment_methods', 'list', '--customer', customerId).data.some((p) => p.id === saved.id), 'gone from the Stripe customer');
    assert.equal(stripe('payment_methods', 'retrieve', saved.id).customer, null);

    const other = stripe('customers', 'create', '--description', `e2e other ${tag}`);
    try {
      const theirs = stripe('payment_methods', 'attach', 'pm_card_visa', '--customer', other.id);
      const del = await call('DELETE', `/me/cards/${theirs.id}`, { token: u.token });
      assert.equal(del.status, 404, `deleting another customer's card answered ${del.status}`);
      assert.equal(stripe('payment_methods', 'retrieve', theirs.id).customer, other.id, 'their card stays attached');
    } finally {
      stripe('customers', 'delete', other.id, '--confirm');
    }
  });

  await check('data export completes and the JSON holds profile, orders, wishlist and cart', async () => {
    await fresh();
    assert.equal((await call('PUT', `/wishlist/${wished.id}`, { token: u.token, ip: u.ip })).status, 204);
    assert.equal((await call('PUT', `/cart/items/${carted.id}`, { token: u.token, ip: u.ip, body: { quantity: 1 } })).status, 200);
    const co = await call('POST', '/checkout', { token: u.token, ip: u.ip });
    assert.equal(co.status, 200, JSON.stringify(co.data));
    order = (await call('GET', `/orders/${co.data.orderId}`, { token: u.token })).data;

    await pg.goto(`${WEB}/account/privacy`);
    await pg.getByRole('button', { name: 'Request export' }).click();
    const download = pg.getByRole('link', { name: 'Download' });
    await download.waitFor({ timeout: 120_000 });
    exportUrl = await download.getAttribute('href');
    const [req] = (await call('GET', '/me/data-requests', { token: u.token })).data;
    assert.equal(req.status, 'COMPLETED');
    const res = await fetch(exportUrl);
    assert.equal(res.status, 200);
    const data = await res.json();
    const json = JSON.stringify(data);
    for (const [what, value] of [['email', u.email], ['user id', u.user.id], ['order id', order.id], ['wishlist product', wished.id], ['cart product', carted.id]])
      assert.ok(json.includes(value), `export has the ${what}`);
    assert.ok(!json.includes('password'), 'export carries no password hash');
    const unsigned = await status(exportUrl.split('?')[0]);
    return `keys: ${Object.keys(data).join(', ')}; unsigned export URL answers ${unsigned} (LocalStack does not enforce the bucket policy)`;
  });

  await check('account deletion during a storage outage fails and leaves the account working', async () => {
    const ls = localstack();
    execFileSync('docker', ['exec', ls, 'sh', '-c', 'rm -rf /tmp/shop-media-backup && awslocal s3 sync s3://shop-media /tmp/shop-media-backup --quiet']);
    execFileSync('docker', ['stop', ls]);
    try {
      await deleteAccountInUi();
      const failed = await until('DELETE request FAILED', () => ['FAILED', 'COMPLETED'].includes(dataRequest('DELETE')) && dataRequest('DELETE'), 180_000, 2000);
      assert.equal(failed, 'FAILED');
      const back = await login(u.email, u.password, u.ip);
      assert.equal(back.status, 200, `login after the failed deletion answered ${back.status}`);
      u.token = back.token;
      const me = (await call('GET', '/me', { token: u.token })).data;
      assert.equal(me.email, u.email);
      assert.equal(me.firstName, 'E2e');
      const [latest] = (await call('GET', '/me/data-requests', { token: u.token })).data;
      assert.deepEqual([latest.type, latest.status], ['DELETE', 'FAILED']);
    } finally {
      execFileSync('docker', ['start', ls]);
      await until('shop-media bucket and policy', () => {
        try {
          execFileSync('docker', ['exec', ls, 'awslocal', 's3api', 'get-bucket-policy', '--bucket', 'shop-media'], { stdio: 'ignore' });
          return true;
        } catch {
          return false;
        }
      }, 120_000, 2000);
      execFileSync('docker', ['exec', ls, 'awslocal', 's3', 'sync', '/tmp/shop-media-backup', 's3://shop-media', '--quiet']);
    }
    assert.equal(await status(avatarUrl), 200, 'avatar restored after LocalStack restart');
  });

  await check('account deletion after recovery anonymizes the user, removes files and cards, keeps orders', async () => {
    const extra = stripe('payment_methods', 'attach', 'pm_card_visa', '--customer', customerId);
    const session = await login(u.email, u.password, u.ip);
    assert.equal(await status(exportUrl), 200, 'export still downloadable before deletion');
    await deleteAccountInUi();
    assert.equal(await until('DELETE request settles', () => ['FAILED', 'COMPLETED'].includes(dataRequest('DELETE')) && dataRequest('DELETE'), 120_000, 2000), 'COMPLETED');
    const results = {
      login: (await login(u.email, u.password, u.ip)).status,
      refresh: (await call('POST', '/auth/refresh', { cookie: session.cookie })).status,
      avatar: await status(avatarUrl),
      export: await status(exportUrl),
      cards: stripe('payment_methods', 'list', '--customer', customerId).data.map((p) => p.id),
    };
    const kept = (await call('GET', `/admin/orders/${order.id}`, { token: admin })).data;
    const listed = (await call('GET', `/admin/orders?q=${order.number}`, { token: admin })).data.content.find((o) => o.id === order.id);
    if (kept.status === 'PENDING_PAYMENT') await call('PATCH', `/admin/orders/${order.id}/status`, { token: admin, body: { status: 'CANCELLED' } });
    const row = sql(`select email, first_name, last_name, avatar_key is null, deleted_at is not null from users where id = '${u.user.id}'`);
    console.log(`    after deletion: ${JSON.stringify(results)}; order customer ${JSON.stringify(kept.customer)}; user row ${row}`);
    assert.equal(results.login, 401);
    assert.equal(results.refresh, 401);
    assert.equal(results.avatar, 404, 'avatar file removed');
    assert.equal(results.export, 404, 'export file removed');
    assert.ok(!results.cards.includes(extra.id), 'cards detached');
    assert.equal(kept.items.length, order.items.length, 'order kept with its items');
    assert.notEqual(kept.customer.email, u.email, 'order customer email anonymized');
    assert.notEqual(listed?.customerEmail, u.email, 'order list email anonymized');
    assert.notEqual(kept.customer.lastName, 'account', 'order customer name anonymized');
    return `order #${order.number} now belongs to ${kept.customer.email}`;
  });
} finally {
  await browser.close();
}
finish('ACCOUNT E2E');
