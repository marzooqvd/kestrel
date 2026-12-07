import { execFileSync } from 'node:child_process';
import { createHmac } from 'node:crypto';
import { readFileSync, statSync } from 'node:fs';

export const API = process.env.API ?? 'http://localhost:8080/api';
export const WEB = 'http://localhost:5173';
export const ADMIN = 'http://localhost:5174';
export const tag = Date.now().toString(36);

let clients = 0;
export const newIp = () => (clients++, `10.${process.pid % 250}.${clients >> 8}.${clients & 255}`);

export async function call(method, path, { token, body, cookie, ip, raw, headers } = {}) {
  const res = await fetch(API + path, {
    method,
    headers: {
      ...(body !== undefined ? { 'content-type': 'application/json' } : {}),
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      ...(cookie ? { cookie } : {}),
      ...(ip ? { 'x-forwarded-for': ip } : {}),
      ...headers,
    },
    body: raw ?? (body !== undefined ? JSON.stringify(body) : undefined),
  });
  const text = await res.text();
  let data = text;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {}
  return { status: res.status, data, cookie: res.headers.get('set-cookie')?.split(';')[0] ?? null };
}

export async function until(label, fn, timeoutMs = 60_000, everyMs = 1000) {
  const end = Date.now() + timeoutMs;
  for (;;) {
    const v = await fn();
    if (v) return v;
    if (Date.now() > end) throw new Error(`timed out waiting for ${label}`);
    await new Promise((r) => setTimeout(r, everyMs));
  }
}

export async function login(email, password, ip = newIp()) {
  const r = await call('POST', '/auth/login', { body: { email, password }, ip });
  return { ...r, token: r.data?.accessToken, ip };
}

export const adminToken = async () => (await login('admin@shop.test', 'Admin123!')).token;

export async function register(prefix, ip = newIp()) {
  const email = `${prefix}+${tag}-${clients}-${Math.random().toString(36).slice(2, 7)}@shop.test`;
  const password = 'E2eTest123!';
  const r = await call('POST', '/auth/register', { body: { firstName: 'E2e', lastName: prefix, email, password }, ip });
  if (r.status !== 201) throw new Error(`register ${email}: ${r.status} ${JSON.stringify(r.data)}`);
  return { email, password, ip, token: r.data.accessToken, user: r.data.user, cookie: r.cookie };
}

const container = (port) => execFileSync('docker', ['ps', '-q', '--filter', `publish=${port}`]).toString().trim();
let postgres;
export function sql(query) {
  postgres ??= container(5433);
  return execFileSync('docker', ['exec', '-i', postgres, 'psql', '-U', 'shop', '-d', 'shop', '-At', '-F', '|', '-c', query])
    .toString()
    .trim();
}
export const localstack = () => container(4567);

export function stripe(...args) {
  const out = execFileSync('stripe', args, {
    stdio: ['ignore', 'pipe', 'pipe'],
    env: { ...process.env, PATH: `${process.env.HOME}/.stripe/bin:${process.env.PATH}` },
  }).toString();
  return JSON.parse(out.slice(out.indexOf('{')));
}

function webhookSecret() {
  if (process.env.STRIPE_WEBHOOK_SECRET) return process.env.STRIPE_WEBHOOK_SECRET;
  const env = readFileSync(process.env.ENV_FILE ?? new URL('../.env', import.meta.url), 'utf8');
  return env.match(/^STRIPE_WEBHOOK_SECRET=["']?([^"'\n]+)/m)[1];
}

export function postWebhook(body, ip) {
  const t = Math.floor(Date.now() / 1000);
  const v1 = createHmac('sha256', webhookSecret()).update(`${t}.${body}`).digest('hex');
  return call('POST', '/webhooks/stripe', { raw: body, ip, headers: { 'content-type': 'application/json', 'stripe-signature': `t=${t},v1=${v1}` } });
}

export const sessionEvent = (type, id, orderId, paymentIntent) =>
  JSON.stringify({
    id,
    object: 'event',
    type,
    created: Math.floor(Date.now() / 1000),
    livemode: false,
    data: {
      object: {
        id: `cs_test_${id}`,
        object: 'checkout.session',
        payment_status: type === 'checkout.session.completed' ? 'paid' : 'unpaid',
        payment_intent: paymentIntent,
        metadata: { orderId },
        collected_information: {
          shipping_details: { name: 'Race Test', address: { line1: '1 Market St', line2: null, city: 'San Francisco', state: 'CA', postal_code: '94105', country: 'US' } },
        },
      },
    },
  });

const LOG = process.env.API_LOG;
export const logMark = () => (LOG ? statSync(LOG).size : 0);
export function logSince(mark, pattern) {
  if (!LOG) return null;
  return readFileSync(LOG).subarray(mark).toString().split('\n').filter((l) => pattern.test(l));
}

export async function tagClient(context, ip) {
  const add = (route) => route.continue({ headers: { ...route.request().headers(), 'x-forwarded-for': ip } });
  await context.route(`${WEB}/api/**`, add);
  await context.route(`${ADMIN}/admin-api/**`, add);
}

export async function signIn(page, base, email, password) {
  await page.goto(`${base}/login`);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.locator('form').getByRole('button', { name: 'Sign in' }).click();
  await page.waitForURL((u) => !u.pathname.startsWith('/login'));
}

export const hist = (statuses) =>
  Object.entries(Object.groupBy(statuses, (s) => s))
    .map(([s, l]) => `${s}×${l.length}`)
    .join(' ');

const failures = [];
export async function check(name, fn) {
  const started = Date.now();
  try {
    const note = await fn();
    console.log(`✓ ${name}${note ? `: ${note}` : ''} (${((Date.now() - started) / 1000).toFixed(1)}s)`);
  } catch (e) {
    failures.push(name);
    console.log(`✗ ${name}\n    ${String(e?.stack ?? e).split('\n').slice(0, 6).join('\n    ')}`);
  }
}

export function finish(suite) {
  if (failures.length) {
    console.log(`\n${suite} FAILED (${failures.length}):\n  - ${failures.join('\n  - ')}`);
    process.exit(1);
  }
  console.log(`\n${suite} PASSED`);
  process.exit(0);
}
