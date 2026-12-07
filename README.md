# Kestrel: e-commerce demo

A Spring Boot 4 API, a Svelte storefront, and a Svelte admin dashboard that share one design system. Payments run through Stripe Checkout in sandbox mode, and Stripe webhooks settle orders and refunds.

| Folder | What it is | Port |
| --- | --- | --- |
| `backend/` | Spring Boot 4.1 API, Java 25, Flyway, JWT access tokens with rotating refresh tokens | 8080 (`/api`) |
| `frontend/website/` | Storefront (SvelteKit SPA) | 5173 |
| `frontend/admin/` | Admin dashboard (SvelteKit SPA), for ADMIN and MANAGER only | 5174 |
| `frontend/design-system/` | `@shop/ui`: tokens, components, and the `ProductLayout` renderer both apps use | |
| `frontend/api/` | `@shop/api`: contract types and the API client with token refresh | |
| `e2e/` | Smoke and UI runs against the live stack | |
| `docs/contract.md` | The API and product-layout contract | |

Docker runs Postgres on 5433 and LocalStack S3 on 4567. Those ports avoid the 5432 and 4566 that other local projects use.

## Run it

You need Docker, JDK 25 (`brew install openjdk@25`), Node 26 with pnpm, and the Stripe CLI logged in to your sandbox.

1. Copy `.example.env` to `.env` and fill in `STRIPE_SECRET_KEY`, `STRIPE_PUBLISHABLE_KEY`, and `JWT_ACCESS_SECRET` (`openssl rand -base64 48`).
2. Start Postgres and LocalStack:

   ```sh
   docker compose up -d
   ```

3. Start the webhook forwarder. It writes `STRIPE_WEBHOOK_SECRET` into `.env`, so start it before the API:

   ```sh
   scripts/dev-stripe.sh
   ```

4. Start the API in a second terminal. Flyway creates the schema, and the first start seeds accounts and a catalog:

   ```sh
   cd backend
   JAVA_HOME=/opt/homebrew/opt/openjdk@25 ./mvnw spring-boot:run
   ```

5. Start the apps in a third terminal:

   ```sh
   cd frontend
   pnpm install
   pnpm --filter website dev   # http://localhost:5173
   pnpm --filter admin dev     # http://localhost:5174
   ```

Seeded accounts:

| Email | Password | Role |
| --- | --- | --- |
| `admin@shop.test` | `Admin123!` | ADMIN |
| `manager@shop.test` | `Manager123!` | MANAGER (everything except Users) |
| `customer@shop.test` | `Customer123!` | CUSTOMER |

Pay with the Stripe test card `4242 4242 4242 4242`, any future expiry date, and any CVC.

## Test it

Run each block from the repository root.

```sh
cd backend && JAVA_HOME=/opt/homebrew/opt/openjdk@25 ./mvnw test   # integration tests (Testcontainers: Postgres, LocalStack)
```

```sh
cd frontend && pnpm -r check && pnpm -r test   # svelte-check and vitest
```

The end-to-end suites run against the whole stack from "Run it". The fault suite also needs the Stripe fault proxy in front of the API:

```sh
node e2e/stripe-proxy.mjs                                    # terminal 4: pass-through proxy to api.stripe.com on :12111
STRIPE_API_BASE=http://localhost:12111 STRIPE_READ_TIMEOUT=5s \
  JAVA_HOME=/opt/homebrew/opt/openjdk@25 ./mvnw spring-boot:run   # in backend/, instead of step 4
```

```sh
cd e2e && pnpm install && npx playwright install webkit
node run-all.mjs   # every suite below, then a summary table
```

| Suite | What it proves against the live stack |
| --- | --- |
| `smoke.mjs` | Auth and token rotation, catalog filters, cart, a real Stripe sandbox payment, webhook-settled refunds that restock, stock reservation |
| `ui.mjs` | Admin layout change on the storefront, a session surviving reload, saving a card and paying with it, a dashboard refund |
| `admin.mjs` | Categories, products with images in S3, per-product layouts, manager limits, staff users, deactivation ending sessions at once, shipping |
| `account.mjs` | Avatars, password change, card removal in Stripe, data export, account deletion through a storage outage |
| `browsers.mjs` | Two tabs refreshing together, WebKit (Safari engine), phone and tablet layouts, the unreachable-API page |
| `races.mjs` | Last-unit checkouts, admin edits during checkouts, concurrent refunds, duplicate webhooks, sign-up collisions, a 40-customer busy day |
| `faults.mjs` | Stripe timeouts and dropped connections on refunds, a rejected refund, a second payment refunded automatically, session expiry |
| `ratelimit.mjs` | Login lockout, per-IP and per-user limits, `Retry-After`, exempt webhook and health checks |

The browser suites drive installed Google Chrome, because Stripe's hosted page never finishes loading in Playwright's bundled headless shell. Each simulated client sends its own `X-Forwarded-For`, which the API trusts only from loopback and private addresses. Each run adds test users and orders to the database, and `account.mjs` stops LocalStack for a few seconds.

```sh
node scripts/comments.mjs   # lists any code comment and exits 1; the codebase keeps none
```

## How payments flow

1. `POST /api/checkout` turns the cart into a `PENDING_PAYMENT` order, reserves its stock, and creates a card-only Stripe Checkout Session in USD that expires after 31 minutes. Cancelling or expiring the order releases the stock.
2. The customer pays on Stripe's hosted page.
3. `checkout.session.completed` marks the order `PAID`, saves the shipping address, and clears the cart. A payment that arrives for an order that is no longer payable is refunded in full automatically.
4. An admin refund is saved as `PENDING` before Stripe is called. If Stripe rejects it, it becomes `FAILED`. If the outcome is unknown (a timeout), it stays `PENDING`, and a job retries it every minute with the same idempotency key. `charge.refunded` and `refund.updated` settle it, and the order becomes `PARTIALLY_REFUNDED` or `REFUNDED`.

The Stripe client reads `app.stripe.api-base` (`STRIPE_API_BASE`, default `https://api.stripe.com`), `app.stripe.connect-timeout` (`STRIPE_CONNECT_TIMEOUT`, default `5s`) and `app.stripe.read-timeout` (`STRIPE_READ_TIMEOUT`, default `15s`), and it never retries on its own. An e2e run can point the base at a fault-injecting proxy in front of Stripe. A response slower than the read timeout counts as an unknown outcome, which for a refund is step 4.

The webhook records each Stripe event id before it acts, so a redelivered event changes nothing. Each status change checks the current status first, so events that arrive out of order end in the same state.

## Rate limits

Every request counts against a per-IP limit, and costly actions also count per user or per email: login, failed logins, registration, refresh, password change, checkout, data requests and uploads. Over a limit the API answers 429 with code 1007 and a `Retry-After` header. The Stripe webhook and `/actuator/health` are never limited. `docs/contract.md` lists every limit and its `app.rate-limits` key.

The API takes the client IP from `X-Forwarded-For` only when the request comes from loopback or a private-range proxy. Both Vite dev proxies send it. An e2e run on the same machine can send `X-Forwarded-For: 203.0.113.N` to act as many clients.

## Demo limits

These are deliberate shortcuts for a local demo. Change them before any real deployment.

- The seeder creates the accounts above on an empty database unless the `prod` Spring profile is active.
- The admin app reaches the API through the Vite dev proxy at `/admin-api`. A production build needs the same path routed by a reverse proxy.
- A stuck Stripe 5xx on a refund is cached under its idempotency key for 24 hours, so that refund stays `PENDING` until a webhook settles it or the key expires.
- Rate limits are counted in memory, so each API instance keeps its own counts. Several instances would need a shared store, such as Redis, to enforce one limit across them.
