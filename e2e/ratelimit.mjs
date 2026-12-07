import assert from 'node:assert/strict';

const API = process.env.API ?? 'http://localhost:8080/api';
const WEB = process.env.WEB ?? 'http://localhost:5173';
const step = (msg) => console.log(`✓ ${msg}`);
const ip = () => `10.77.${Math.floor(Math.random() * 250)}.${Math.floor(Math.random() * 250)}`;

async function call(method, path, { client, token, body, base = API } = {}) {
  const res = await fetch(base + path, {
    method,
    headers: {
      ...(client ? { 'x-forwarded-for': client } : {}),
      ...(body ? { 'content-type': 'application/json' } : {}),
      ...(token ? { authorization: `Bearer ${token}` } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  return { status: res.status, retryAfter: res.headers.get('retry-after'), data: text ? JSON.parse(text) : null };
}

function assertLimited(res, label) {
  assert.equal(res.status, 429, `${label}: expected 429, got ${res.status}`);
  assert.equal(res.data.code, 1007);
  assert.ok(Number(res.retryAfter) > 0, `${label}: Retry-After missing`);
}

{
  const client = ip();
  const email = `limit+${Date.now()}@shop.test`;
  assert.equal((await call('POST', '/auth/register', { client, body: { firstName: 'Rate', lastName: 'Limit', email, password: 'Limit123!' } })).status, 201);
  const wrong = [];
  for (let i = 0; i < 5; i++) wrong.push((await call('POST', '/auth/login', { client: ip(), body: { email, password: 'wrong-password' } })).status);
  assert.deepEqual(wrong, [401, 401, 401, 401, 401]);
  const locked = await call('POST', '/auth/login', { client: ip(), body: { email, password: 'Limit123!' } });
  assertLimited(locked, 'sixth login for one email, from a new IP, with the right password');
  const other = await call('POST', '/auth/login', { client: ip(), body: { email: 'customer@shop.test', password: 'Customer123!' } });
  assert.equal(other.status, 200, 'another account is unaffected');
  step(`5 failed logins lock that email even from new IPs and with the right password (Retry-After ${locked.retryAfter}s); other accounts unaffected`);
}

{
  const client = ip();
  const results = await Promise.all(
    Array.from({ length: 25 }, () => call('POST', '/auth/login', { client, body: { email: `nobody+${Math.random()}@shop.test`, password: 'x' } })),
  );
  const limited = results.filter((r) => r.status === 429);
  assert.equal(results.length - limited.length, 20, 'exactly 20 attempts per minute per IP get through, even in a burst');
  assertLimited(limited[0], 'burst of logins from one IP');
  assert.equal((await call('POST', '/auth/login', { client: ip(), body: { email: 'customer@shop.test', password: 'Customer123!' } })).status, 200);
  step('a burst of 25 logins from one IP: 20 pass, 5 get 429; other IPs unaffected');
}

{
  const client = ip();
  const statuses = [];
  for (let i = 0; i < 11; i++) {
    statuses.push((await call('POST', '/auth/register', { client, body: { firstName: 'R', lastName: 'L', email: `reg+${Date.now()}-${i}@shop.test`, password: 'Limit123!' } })).status);
  }
  assert.deepEqual(statuses.slice(0, 10), Array(10).fill(201));
  assert.equal(statuses[10], 429);
  step('registration: 10 per IP, the 11th gets 429');
}

{
  const client = ip();
  const email = `checkout+${Date.now()}@shop.test`;
  await call('POST', '/auth/register', { client, body: { firstName: 'C', lastName: 'L', email, password: 'Limit123!' } });
  const token = (await call('POST', '/auth/login', { client, body: { email, password: 'Limit123!' } })).data.accessToken;
  const statuses = [];
  for (let i = 0; i < 11; i++) statuses.push((await call('POST', '/checkout', { client: ip(), token })).status);
  assert.ok(statuses.slice(0, 10).every((s) => s !== 429), `first 10 checkouts are not limited: ${statuses}`);
  assert.equal(statuses[10], 429, 'the 11th checkout in a minute is limited per user, whatever the IP');
  step('checkout: 10 per minute per user across IPs, the 11th gets 429');
}

{
  const client = ip();
  const results = await Promise.all(Array.from({ length: 310 }, () => call('GET', '/categories', { client })));
  const limited = results.filter((r) => r.status === 429).length;
  assert.equal(limited, 10, `300 general requests per minute per IP, got ${310 - limited} through`);
  assert.equal((await call('GET', '/categories', { client: ip() })).status, 200);
  assert.equal((await call('POST', '/webhooks/stripe', { client, body: {} })).status === 429, false, 'the webhook is never limited');
  assert.equal((await call('GET', '/actuator/health', { client })).status, 200, 'health is never limited');
  step('general API: 300 per minute per IP; webhook and health exempt');
}

{
  const viaProxy = await Promise.all(Array.from({ length: 3 }, () => call('GET', '/categories', { base: `${WEB}/api` })));
  assert.ok(viaProxy.every((r) => r.status === 200), 'browser traffic through the dev proxy is served');
  step('browser traffic through the website proxy is identified per client and served');
}

console.log('\nRATE LIMIT PASSED');
