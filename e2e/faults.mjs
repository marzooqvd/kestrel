import assert from 'node:assert/strict';
import { chromium } from 'playwright';
import { adminToken, call as send, logMark, logSince, newIp, register, stripe, until } from './lib.mjs';
import { payStripeCheckout } from './stripe.mjs';

const PROXY = `http://localhost:${process.env.STRIPE_PROXY_PORT ?? 12111}`;
const step = (msg) => console.log(`✓ ${msg}`);
const ip = newIp();
const call = (method, path, options = {}) => send(method, path, { ip, ...options });

const fault = (rule) => fetch(`${PROXY}/__faults`, { method: 'POST', body: JSON.stringify(rule) });
const clearFaults = () => fetch(`${PROXY}/__faults`, { method: 'DELETE' });
const seen = async () => (await fetch(`${PROXY}/__seen`)).json();

const proxyUp = await fetch(`${PROXY}/__seen`).then((r) => r.ok).catch(() => false);
assert.ok(proxyUp, `start the Stripe proxy (node e2e/stripe-proxy.mjs) and run the API with app.stripe.api-base=${PROXY}`);

const admin = await adminToken();
const { email, token } = await register('faults', ip);
const products = (await call('GET', '/products?inStock=true&size=100')).data.content.filter((p) => p.stock > 10);
const browser = await chromium.launch({ channel: 'chrome' });

async function paidOrder(product, quantity = 1) {
  await call('PUT', `/cart/items/${product.id}`, { token, body: { quantity } });
  const co = await call('POST', '/checkout', { token });
  assert.equal(co.status, 200, JSON.stringify(co.data));
  const page = await browser.newPage();
  await page.goto(co.data.checkoutUrl, { waitUntil: 'domcontentloaded' });
  await payStripeCheckout(page, email);
  await page.close();
  const order = await until('PAID', async () => {
    const o = (await call('GET', `/admin/orders/${co.data.orderId}`, { token: admin })).data;
    return o.status === 'PAID' ? o : null;
  });
  const session = sessionOf(co.data.checkoutUrl);
  return { ...order, paymentIntent: session.payment_intent, stripeCustomer: session.customer };
}

const refundsOn = (paymentIntent) => stripe('refunds', 'list', '--payment-intent', paymentIntent).data;
const sessionOf = (checkoutUrl) => stripe('checkout', 'sessions', 'retrieve', /\/(cs_[A-Za-z0-9_]+)/.exec(checkoutUrl)[1]);

try {
  await clearFaults();

  {
    const order = await paidOrder(products[0]);
    const pi = order.paymentIntent;
    await fault({ method: 'POST', path: '/v1/refunds', mode: 'hang-after-forward', times: 1 });
    const started = Date.now();
    const mark = logMark();
    const refund = await call('POST', `/admin/orders/${order.id}/refunds`, { token: admin, body: { amountCents: order.totalCents, reason: 'timeout after Stripe acted', restock: false } });
    assert.equal(refund.status, 201, JSON.stringify(refund.data));
    assert.ok(['PENDING', 'SUCCEEDED'].includes(refund.data.status), `a timed-out refund is never FAILED: ${refund.data.status}`);
    const unknown = logSince(mark, new RegExp(`Refund ${refund.data.id} has no answer from Stripe yet`));
    if (unknown) assert.equal(unknown.length, 1, 'the API took the unknown-outcome path');
    const settled = await until('refund settled', async () => {
      const o = (await call('GET', `/admin/orders/${order.id}`, { token: admin })).data;
      return o.status === 'REFUNDED' ? o : null;
    });
    assert.equal(settled.refundedCents, order.totalCents);
    assert.equal(refundsOn(pi).length, 1, 'Stripe refunded exactly once');
    const keys = new Set((await seen()).filter((s) => s.method === 'POST' && s.path === '/v1/refunds').map((s) => s.idempotencyKey));
    assert.equal(keys.size, 1, 'every attempt used one idempotency key');
    step(`refund whose reply timed out after Stripe acted: answered ${refund.data.status} after ${Math.round((Date.now() - started) / 1000)}s, settled REFUNDED, one Stripe refund`);
  }

  {
    await clearFaults();
    const order = await paidOrder(products[1]);
    const pi = order.paymentIntent;
    await fault({ method: 'POST', path: '/v1/refunds', mode: 'drop-before', times: 2 });
    const refund = await call('POST', `/admin/orders/${order.id}/refunds`, { token: admin, body: { amountCents: order.totalCents, reason: 'never reached Stripe', restock: false } });
    assert.equal(refund.status, 201, JSON.stringify(refund.data));
    assert.equal(refund.data.status, 'PENDING');
    assert.equal(refundsOn(pi).length, 0, 'Stripe has not seen it yet');
    const dropped = (await seen()).filter((s) => s.method === 'POST' && s.path === '/v1/refunds').length;
    await until('retry job sends the refund and the webhook settles it', async () => {
      const o = (await call('GET', `/admin/orders/${order.id}`, { token: admin })).data;
      return o.status === 'REFUNDED';
    }, 180_000);
    assert.equal(refundsOn(pi).length, 1, 'Stripe refunded exactly once');
    const attempts = (await seen()).filter((s) => s.method === 'POST' && s.path === '/v1/refunds');
    assert.ok(attempts.length >= 2, 'the retry job sent it again');
    assert.equal(new Set(attempts.map((s) => s.idempotencyKey)).size, 1);
    step(`refund that never reached Stripe: the client's ${dropped} dropped attempts, then the retry job resent it with the same key (${attempts.length} attempts), one Stripe refund`);
  }

  {
    await clearFaults();
    const order = await paidOrder(products[2]);
    await fault({
      method: 'POST', path: '/v1/refunds', mode: 'status', status: 400, times: 1,
      body: { error: { type: 'invalid_request_error', code: 'charge_disputed', message: 'This charge is disputed.' } },
    });
    const refund = await call('POST', `/admin/orders/${order.id}/refunds`, { token: admin, body: { amountCents: 500, reason: 'rejected', restock: false } });
    assert.equal(refund.status, 502, JSON.stringify(refund.data));
    assert.equal(refund.data.code, 6004);
    const after = (await call('GET', `/admin/orders/${order.id}`, { token: admin })).data;
    assert.equal(after.refunds.at(-1).status, 'FAILED');
    assert.equal(after.refundableCents, order.totalCents, 'a rejected refund frees the amount');
    step('refund Stripe rejected: 502 code 6004, refund FAILED, amount refundable again');
  }

  {
    await clearFaults();
    const order = await paidOrder(products[3]);
    const customerId = order.stripeCustomer;
    const second = stripe(
      'checkout', 'sessions', 'create',
      '-d', 'mode=payment', '-d', `customer=${customerId}`, '-d', `metadata[orderId]=${order.id}`,
      '-d', `payment_intent_data[metadata][orderId]=${order.id}`,
      '-d', 'success_url=http://localhost:5173/checkout/success', '-d', 'payment_method_types[]=card',
      '-d', 'shipping_address_collection[allowed_countries][]=US',
      '-d', 'line_items[0][quantity]=1', '-d', 'line_items[0][price_data][currency]=usd',
      '-d', `line_items[0][price_data][unit_amount]=${order.totalCents}`, '-d', 'line_items[0][price_data][product_data][name]=Second payment',
    );
    const page = await browser.newPage();
    await page.goto(second.url, { waitUntil: 'domcontentloaded' });
    await payStripeCheckout(page, email);
    await page.close();
    const secondIntent = await until('second payment intent', async () => stripe('checkout', 'sessions', 'retrieve', second.id).payment_intent);
    const refunds = await until('automatic refund of the second payment', async () => {
      const list = refundsOn(secondIntent);
      return list.length ? list : null;
    });
    assert.equal(refunds[0].amount, order.totalCents);
    const unchanged = (await call('GET', `/admin/orders/${order.id}`, { token: admin })).data;
    assert.equal(unchanged.status, 'PAID');
    assert.equal(unchanged.refundedCents, 0);
    step('second real payment for an already paid order was refunded in full automatically; the order stayed PAID');
  }

  {
    const product = products[4];
    const before = (await call('GET', `/products/${product.slug}`)).data.stock;
    await call('PUT', `/cart/items/${product.id}`, { token, body: { quantity: 2 } });
    const co = await call('POST', '/checkout', { token });
    assert.equal((await call('GET', `/products/${product.slug}`)).data.stock, before - 2);
    const sessionId = sessionOf(co.data.checkoutUrl).id;
    stripe('checkout', 'sessions', 'expire', sessionId);
    await until('expired-session webhook cancels the order', async () =>
      (await call('GET', `/admin/orders/${co.data.orderId}`, { token: admin })).data.status === 'CANCELLED');
    assert.equal((await call('GET', `/products/${product.slug}`)).data.stock, before, 'expiry released the stock');
    await call('DELETE', `/cart/items/${product.id}`, { token });
    step('session expired at Stripe: webhook cancelled the order and released its stock');
  }

  console.log('\nFAULTS PASSED');
} finally {
  await clearFaults();
  await browser.close();
}
