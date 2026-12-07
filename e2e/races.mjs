import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { payStripeCheckout } from './stripe.mjs';
import { adminToken, call, check, finish, hist, logMark, logSince, newIp, postWebhook, register, sessionEvent, sql, stripe, tag, until } from './lib.mjs';

const admin = await adminToken();
const leaf = (await call('GET', '/categories')).data[0].children[0];
const mark = logMark();
const created = [];
const orders = [];
let n = 0;

async function product(stock, priceCents = 1500) {
  const body = { name: `Race ${tag} ${++n}`, description: `race fixture ${tag}`, priceCents, currency: 'usd', stock, categoryId: leaf.id, images: [], attributes: {}, active: true, layoutOverride: null };
  const r = await call('POST', '/admin/products', { token: admin, body });
  assert.equal(r.status, 201, JSON.stringify(r.data));
  created.push(r.data.id);
  return r.data;
}

const customers = (count, prefix) => Promise.all(Array.from({ length: count }, () => register(prefix)));
const times = (count, fn) => Promise.all(Array.from({ length: count }, (_, i) => fn(i)));
const stock = (id) => Number(sql(`select stock from products where id = '${id}'`));
const held = (id) =>
  Number(sql(`select coalesce(sum(i.quantity), 0) from order_items i join orders o on o.id = i.order_id where i.product_id = '${id}' and o.status in ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'DELIVERED')`));
const count = (rs, status) => rs.filter((r) => r.status === status).length;
const statuses = (rs) => hist(rs.map((r) => r.status));

async function checkout(c) {
  const r = await call('POST', '/checkout', { token: c.token, ip: c.ip });
  if (r.status === 200) orders.push(r.data.orderId);
  return r;
}

async function fill(cs, p, quantity) {
  const rs = await Promise.all(cs.map((c) => call('PUT', `/cart/items/${p.id}`, { token: c.token, ip: c.ip, body: { quantity } })));
  assert.ok(rs.every((r) => r.status === 200), `cart setup ${statuses(rs)}`);
}

function no5xx(rs, what) {
  const bad = rs.filter((r) => r.status >= 500);
  assert.equal(bad.length, 0, `${what}: ${statuses(rs)}; first 5xx body ${JSON.stringify(bad[0]?.data)}`);
}

await check('last unit: 12 customers check out a product with 3 in stock at once; exactly 3 win', async () => {
  const p = await product(3);
  const cs = await customers(12, 'race-last');
  await fill(cs, p, 1);
  const rs = await Promise.all(cs.map(checkout));
  no5xx(rs, 'checkouts');
  assert.equal(count(rs, 200), 3, statuses(rs));
  assert.equal(count(rs, 409), 9, statuses(rs));
  assert.equal(stock(p.id), 0);
  assert.equal((await call('GET', `/products/${p.slug}`)).data.stock, 0);
  assert.equal(held(p.id), 3);
  return statuses(rs);
});

await check('admin saves a product (same stock as loaded) while checkouts reserve it; stock = initial − reserved', async () => {
  const p = await product(20);
  const cs = await customers(10, 'race-edit');
  await fill(cs, p, 1);
  const loaded = (await call('GET', `/admin/products/${p.id}`, { token: admin })).data;
  const input = { ...Object.fromEntries(['slug', 'description', 'priceCents', 'currency', 'stock', 'categoryId', 'images', 'attributes', 'active', 'layoutOverride'].map((k) => [k, loaded[k]])), expectedStock: loaded.stock, name: `${loaded.name} edited` };
  const before = await Promise.all(cs.slice(0, 5).map(checkout));
  const [put, ...during] = await Promise.all([call('PUT', `/admin/products/${p.id}`, { token: admin, body: input }), ...cs.slice(5).map(checkout)]);
  no5xx([put, ...before, ...during], 'save and checkouts');
  const reserved = count(before, 200) + count(during, 200);
  const now = stock(p.id);
  assert.equal(now, 20 - reserved, `stock ${now} after the admin save (PUT ${put.status}, stock field ${input.stock}); ${reserved} units are held by orders (${held(p.id)} in SQL), so it should be ${20 - reserved}`);
  return `PUT ${put.status}; reserved ${reserved}; stock ${now}`;
});

await check('concurrent refunds on one paid order never accept more than its total', async () => {
  const p = await product(5, 2000);
  const [c] = await customers(1, 'race-refund');
  await fill([c], p, 2);
  const co = await checkout(c);
  assert.equal(co.status, 200, JSON.stringify(co.data));
  const browser = await chromium.launch({ channel: 'chrome' });
  try {
    const pg = await browser.newPage();
    await pg.goto(co.data.checkoutUrl, { waitUntil: 'domcontentloaded' });
    await payStripeCheckout(pg, c.email);
  } finally {
    await browser.close();
  }
  const paid = await until('PAID', async () => {
    const o = (await call('GET', `/admin/orders/${co.data.orderId}`, { token: admin })).data;
    return o.status === 'PAID' && o;
  });
  const part = Math.floor(paid.totalCents * 0.4);
  const rs = await times(6, (i) => call('POST', `/admin/orders/${paid.id}/refunds`, { token: admin, ip: newIp(), body: { amountCents: part, reason: `race ${i}`, restock: false } }));
  const accepted = count(rs, 201) * part;
  const settled = await until('refunds settle', async () => {
    const o = (await call('GET', `/admin/orders/${paid.id}`, { token: admin })).data;
    return o.refunds.every((r) => r.status !== 'PENDING') && o;
  }, 90_000, 2000);
  const pi = sql(`select stripe_payment_intent_id from orders where id = '${paid.id}'`);
  const atStripe = stripe('refunds', 'list', '--payment-intent', pi).data.filter((r) => r.status === 'succeeded').reduce((s, r) => s + r.amount, 0);
  const summary = `${statuses(rs)}; accepted ${accepted} of ${paid.totalCents}; settled ${settled.refundedCents}; Stripe refunded ${atStripe}; refunds ${hist(settled.refunds.map((r) => r.status))}`;
  assert.ok(accepted <= paid.totalCents, summary);
  assert.ok(settled.refundedCents <= paid.totalCents && atStripe <= paid.totalCents, summary);
  no5xx(rs, `refund requests (${summary})`);
  return summary;
});

await check('the same signed checkout.session.completed delivered 20× at once is processed once', async () => {
  const p = await product(10);
  const [c] = await customers(1, 'race-hook');
  await fill([c], p, 2);
  const co = await checkout(c);
  const number = (await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data.number;
  const from = logMark();
  const id = `evt_e2e_${tag}_dup`;
  const body = sessionEvent('checkout.session.completed', id, co.data.orderId, `pi_e2e_${tag}_dup`);
  const rs = await times(20, () => postWebhook(body, newIp()));
  no5xx(rs, 'deliveries');
  assert.ok(rs.every((r) => r.status < 300), statuses(rs));
  const o = (await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data;
  assert.equal(o.status, 'PAID');
  assert.equal(o.shippingAddress?.line1, '1 Market St');
  assert.equal((await call('GET', '/cart', { token: c.token })).data.itemCount, 0, 'cart cleared');
  assert.equal(sql(`select count(*) from stripe_events where id = '${id}'`), '1');
  await call('PUT', `/cart/items/${p.id}`, { token: c.token, ip: c.ip, body: { quantity: 1 } });
  const again = await times(5, () => postWebhook(body, newIp()));
  no5xx(again, 'redeliveries');
  assert.equal((await call('GET', '/cart', { token: c.token })).data.itemCount, 1, 'a redelivered event cleared the cart filled after payment');
  const paidLines = logSince(from, new RegExp(`Order ${number} paid\\b`));
  if (paidLines) assert.equal(paidLines.length, 1, paidLines.join('\n'));
  assert.equal(stock(p.id), 8);
  return `${statuses(rs)}, then 5 redeliveries ${statuses(again)}; ${paidLines ? `${paidLines.length} "paid" log line` : 'API_LOG unset'}`;
});

await check('10 distinct completed events for one order at once make one PAID transition and no refund', async () => {
  const p = await product(10);
  const [c] = await customers(1, 'race-hook2');
  await fill([c], p, 1);
  const co = await checkout(c);
  const number = (await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data.number;
  const from = logMark();
  const rs = await times(10, (i) => postWebhook(sessionEvent('checkout.session.completed', `evt_e2e_${tag}_d${i}`, co.data.orderId, `pi_e2e_${tag}_d`), newIp()));
  no5xx(rs, 'deliveries');
  assert.equal((await call('GET', `/orders/${co.data.orderId}`, { token: c.token })).data.status, 'PAID');
  const lines = logSince(from, new RegExp(`Order ${number} (paid\\b|is .*refunded)`));
  if (lines) assert.deepEqual(lines.map((l) => l.replace(/.*: /, '')), [`Order ${number} paid`]);
  return statuses(rs);
});

await check('15 concurrent registrations with one email: one 201, the rest 409, no 5xx', async () => {
  const email = `same+${tag}@shop.test`;
  const rs = await times(15, () => call('POST', '/auth/register', { ip: newIp(), body: { firstName: 'Same', lastName: 'Email', email, password: 'Same12345!' } }));
  no5xx(rs, 'registrations');
  assert.equal(count(rs, 201), 1, statuses(rs));
  assert.equal(count(rs, 409), 14, statuses(rs));
  assert.equal(sql(`select count(*) from users where email = '${email}'`), '1');
  return statuses(rs);
});

await check('one refresh cookie presented 10× at once: no 5xx (outcome recorded)', async () => {
  const u = await register('race-refresh');
  const rs = await times(10, () => call('POST', '/auth/refresh', { cookie: u.cookie, ip: u.ip }));
  no5xx(rs, 'refreshes');
  const winners = rs.filter((r) => r.status === 200);
  const after = await Promise.all(winners.map((r) => call('POST', '/auth/refresh', { cookie: r.cookie, ip: u.ip })));
  const live = sql(`select count(*) from refresh_tokens where user_id = '${u.user.id}' and revoked_at is null and expires_at > now()`);
  return `concurrent ${statuses(rs)}; each winner's rotated cookie then answers ${statuses(after) || 'n/a'}; unrevoked tokens left ${live}`;
});

await check('cart updates, merges and wishlist PUTs for one user at once stay consistent with no 5xx', async () => {
  const [p1, p2] = await Promise.all([product(10, 1200), product(10, 800)]);
  const [c] = await customers(1, 'race-cart');
  const o = { token: c.token, ip: c.ip };
  const q = () => 1 + Math.floor(Math.random() * 8);
  const ops = [
    ...Array.from({ length: 20 }, () => () => call('PUT', `/cart/items/${p1.id}`, { ...o, body: { quantity: q() } })),
    ...Array.from({ length: 10 }, () => () => call('POST', '/cart/merge', { ...o, body: { items: [{ productId: p1.id, quantity: q() }, { productId: p2.id, quantity: q() }] } })),
    ...Array.from({ length: 10 }, () => () => call('PUT', `/cart/items/${p2.id}`, { ...o, body: { quantity: q() } })),
    ...Array.from({ length: 5 }, () => () => call('DELETE', `/cart/items/${p2.id}`, o)),
  ].sort(() => Math.random() - 0.5);
  const rs = await Promise.all(ops.map((op) => op()));
  no5xx(rs, 'cart writes');
  const cart = (await call('GET', '/cart', o)).data;
  const ids = cart.items.map((l) => l.product.id);
  assert.equal(new Set(ids).size, ids.length, 'one line per product');
  for (const l of cart.items) assert.ok(l.quantity > 0 && l.quantity <= 10, `${l.product.name} quantity ${l.quantity}`);
  assert.equal(cart.itemCount, cart.items.reduce((s, l) => s + l.quantity, 0));
  assert.equal(cart.subtotalCents, cart.items.reduce((s, l) => s + l.quantity * l.product.priceCents, 0));
  assert.equal(sql(`select count(*) from cart_items where user_id = '${c.user.id}'`), String(cart.items.length));
  const wl = await times(20, () => call('PUT', `/wishlist/${p1.id}`, o));
  no5xx(wl, 'wishlist PUTs');
  assert.equal(count(wl, 204), 20, statuses(wl));
  assert.equal((await call('GET', '/wishlist', o)).data.filter((p) => p.id === p1.id).length, 1);
  const wd = await times(10, () => call('DELETE', `/wishlist/${p1.id}`, o));
  no5xx(wd, 'wishlist DELETEs');
  assert.ok(!(await call('GET', '/wishlist', o)).data.some((p) => p.id === p1.id));
  return `cart writes ${statuses(rs)}; final ${cart.items.map((l) => l.quantity).join('+')} items; wishlist PUT ${statuses(wl)}, DELETE ${statuses(wd)}`;
});

await check('admin cancel racing other checkouts and expiry webhooks conserves stock', async () => {
  const p = await product(10);
  const [a, ...others] = await customers(7, 'race-cancel');
  await fill([a], p, 3);
  const coA = await checkout(a);
  assert.equal(coA.status, 200);
  assert.equal(stock(p.id), 7);
  await fill(others, p, 2);
  const [cancel, expiries, checkouts] = await Promise.all([
    call('PATCH', `/admin/orders/${coA.data.orderId}/status`, { token: admin, body: { status: 'CANCELLED' } }),
    times(3, (i) => postWebhook(sessionEvent('checkout.session.expired', `evt_e2e_${tag}_exp${i}`, coA.data.orderId, null), newIp())),
    Promise.all(others.map(checkout)),
  ]);
  const reserved = 2 * count(checkouts, 200);
  const summary = `cancel ${cancel.status}, expiry webhooks ${statuses(expiries)}, checkouts ${statuses(checkouts)}, stock ${stock(p.id)} (expected ${10 - reserved})`;
  assert.equal((await call('GET', `/admin/orders/${coA.data.orderId}`, { token: admin })).data.status, 'CANCELLED');
  assert.equal(stock(p.id), 10 - reserved, `${summary}, held ${held(p.id)}`);
  assert.equal(held(p.id), reserved);
  no5xx([cancel, ...expiries, ...checkouts], summary);
  return summary;
});

await check('three admins cancel one pending order at once: stock released once, no 5xx', async () => {
  const p = await product(10);
  const [c] = await customers(1, 'race-cancel2');
  await fill([c], p, 4);
  const co = await checkout(c);
  assert.equal(co.status, 200);
  const rs = await times(3, () => call('PATCH', `/admin/orders/${co.data.orderId}/status`, { token: admin, ip: newIp(), body: { status: 'CANCELLED' } }));
  const summary = `cancels ${statuses(rs)}; stock ${stock(p.id)}`;
  assert.equal(stock(p.id), 10, summary);
  assert.equal((await call('GET', `/admin/orders/${co.data.orderId}`, { token: admin })).data.status, 'CANCELLED');
  no5xx(rs, `stock released once, but ${summary}`);
  return summary;
});

await check('busy day: 40 customers browse, filter, cart and check out while staff cancel and Stripe pays', async () => {
  const fixture = await Promise.all([3, 5, 8, 15, 30, 50].map((s, i) => product(s, 1000 + i * 750)));
  const start = Object.fromEntries(fixture.map((p) => [p.id, p.stock]));
  const cs = await customers(40, 'busy');
  const cats = (await call('GET', '/categories')).data;
  const log = [];
  const runOrders = [];
  const pick = (list) => list[Math.floor(Math.random() * list.length)];
  async function hit(what, method, path, opts) {
    const r = await call(method, path, opts);
    log.push({ what, status: r.status, data: r.data });
    return r;
  }
  async function shop(c) {
    const o = { token: c.token, ip: c.ip };
    await hit('categories', 'GET', '/categories', o);
    await hit('category', 'GET', `/products?category=${pick(cats).slug}&sort=price_asc`, o);
    await hit('filter', 'GET', `/products?q=${encodeURIComponent(`race ${tag}`)}&inStock=true&minPrice=500&maxPrice=10000&sort=price_desc`, o);
    const chosen = fixture.filter(() => Math.random() < 0.4);
    for (const p of chosen.length ? chosen : [pick(fixture)]) {
      await hit('product', 'GET', `/products/${p.slug}`, o);
      await hit('related', 'GET', `/products/${p.slug}/related?limit=4`, o);
      await hit('cart', 'PUT', `/cart/items/${p.id}`, { ...o, body: { quantity: 1 + Math.floor(Math.random() * 3) } });
    }
    if (Math.random() < 0.3) await hit('wishlist', 'PUT', `/wishlist/${pick(fixture).id}`, o);
    await hit('view cart', 'GET', '/cart', o);
    const co = await hit('checkout', 'POST', '/checkout', o);
    if (co.status === 200) runOrders.push(co.data.orderId), orders.push(co.data.orderId);
    await hit('orders', 'GET', '/orders', o);
  }
  let open = true;
  async function staff() {
    let done = 0;
    while (open || done < runOrders.length) {
      await hit('stats', 'GET', '/admin/stats', { token: admin, ip: '10.250.0.1' });
      if (done < runOrders.length) {
        const id = runOrders[done];
        if (done % 2) await hit('cancel', 'PATCH', `/admin/orders/${id}/status`, { token: admin, ip: '10.250.0.1', body: { status: 'CANCELLED' } });
        else log.push({ what: 'webhook', ...(await postWebhook(sessionEvent('checkout.session.completed', `evt_e2e_${tag}_busy${done}`, id, `pi_e2e_${tag}_busy${done}`), '10.250.0.2')) });
        done++;
      } else await new Promise((r) => setTimeout(r, 100));
    }
  }
  const started = Date.now();
  const staffDone = staff();
  await Promise.all(cs.map(shop));
  open = false;
  await staffDone;
  const seconds = ((Date.now() - started) / 1000).toFixed(1);
  const bad = log.filter((r) => r.status >= 500).map((r) => `${r.what} ${r.status} ${JSON.stringify(r.data).slice(0, 160)}`);
  const drift = fixture.map((p) => ({ product: p.name, start: start[p.id], stock: stock(p.id), held: held(p.id) })).filter((d) => d.stock + d.held !== d.start);
  const by = (what) => statuses(log.filter((r) => r.what === what));
  console.log(`    ${log.length} requests in ${seconds}s: ${statuses(log)}; checkout ${by('checkout')}; cart ${by('cart')}; cancel ${by('cancel')}; webhook ${by('webhook')}`);
  assert.deepEqual(bad, [], 'no 5xx');
  assert.deepEqual(drift, [], 'stock + held = start for every fixture product');
  return `${runOrders.length} orders; stock conserved on ${fixture.length} products`;
});

await Promise.all(orders.map((id) => call('PATCH', `/admin/orders/${id}/status`, { token: admin, body: { status: 'CANCELLED' } })));
await Promise.all(created.map((id) => call('DELETE', `/admin/products/${id}`, { token: admin })));
const errors = logSince(mark, /\bERROR\b/);
if (errors) console.log(`    API log during the run: ${errors.length} ERROR line(s)${errors.length ? `\n    ${errors.slice(0, 5).map((l) => l.slice(0, 220)).join('\n    ')}` : ''}`);
finish('RACES E2E');
