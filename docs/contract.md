# API and layout contract

The backend, the website and the admin panel all build against this file. Change it here first, then in code.

## Runtime

| Piece | Port | Notes |
| --- | --- | --- |
| Spring Boot API | 8080 | `server.servlet.context-path: /api` |
| Website (SvelteKit SPA) | 5173 | Vite proxy `/api` → `http://localhost:8080` with `xfwd: true`, so the API sees the browser's address in `X-Forwarded-For` |
| Admin (SvelteKit SPA) | 5174 | Vite proxy `/admin-api` → `http://localhost:8080/api` with `xfwd: true`, and `cookiePathRewrite: { '/api/auth': '/admin-api/auth' }` so the admin and website refresh cookies never overwrite each other on `localhost` |
| Postgres | 5433 | docker compose |
| LocalStack S3 | 4567 | bucket `shop-media`; `public/*` is world-readable, `exports/*` is private (presigned URLs) |

Money is always integer minor units (`priceCents`, `totalCents`) plus a lowercase ISO currency. The store sells in one currency, `usd` (`app.store-currency`), and every product and order uses it. IDs are UUID strings. Timestamps are ISO-8601 instants.

## Auth

The access token is a short-lived HS256 JWT (`sub` = user id, `role` claim, 15 min). The client keeps it in memory and sends `Authorization: Bearer <token>`.

The refresh token is an opaque random string in an `HttpOnly; SameSite=Strict; Path=/api/auth` cookie named `refresh_token` (7 days; `Secure` whenever the request reached the API over HTTPS, judged from `X-Forwarded-Proto` behind a trusted proxy, because WebKit drops `Secure` cookies on plain `http://localhost`). Every authenticated request is checked against the user's current state: a deactivated, deleted or re-roled user loses access at their next request, not when the access token expires. It's stored server-side as a SHA-256 hash. Every refresh rotates it. Presenting an already-rotated token revokes the whole family (one login), which logs that session out everywhere.

On a 401 the clients call `POST /auth/refresh` once, retry the original request, and send the user to login if the refresh answers 401. Any other failure (network, 5xx) keeps the session and surfaces as an error. Tabs of one browser take a Web Lock around refresh so they never replay the same token. On page load, a client restores the session by calling refresh.

| Method | Path | Body | Response |
| --- | --- | --- | --- |
| POST | `/auth/register` | `{firstName, lastName, email, password}` (password ≥ 8) | 201 `AuthResponse` + cookie |
| POST | `/auth/login` | `{email, password}` | 200 `AuthResponse` + cookie |
| POST | `/auth/refresh` | cookie | 200 `AuthResponse` + rotated cookie; 204 with no body when the request carries no refresh cookie (a guest); 401 when the cookie is expired, revoked or reused |
| POST | `/auth/logout` | cookie | 204, revokes the family, clears the cookie |

```ts
type Role = 'ADMIN' | 'MANAGER' | 'CUSTOMER';
type User = { id: string; firstName: string; lastName: string; email: string; role: Role; avatarUrl: string | null; active: boolean; createdAt: string };
type AuthResponse = { accessToken: string; expiresIn: number /* seconds */; user: User };
```

Seeded dev accounts (created on startup when the users table is empty): `admin@shop.test` / `Admin123!` (ADMIN), `manager@shop.test` / `Manager123!` (MANAGER), `customer@shop.test` / `Customer123!` (CUSTOMER).

## Errors

Every error is an RFC 9457 `ProblemDetail`:

```ts
type Problem = { status: number; title: string; detail: string; code: number; timestamp: string; errors?: { field: string; message: string }[] };
```

Code ranges: 1xxx general, 2xxx auth, 3xxx user, 4xxx catalog, 5xxx cart/wishlist, 6xxx checkout/orders/refunds.

A request over a rate limit gets 429 with code 1007 and a `Retry-After` header. See Rate limits.

## Rate limits

The API counts requests in fixed windows kept in memory. A window starts with the first request it counts and runs its full length. Every request counts against one per-IP limit. A signed-in user's request to an endpoint in the per-user rows also counts against that user's limit. Rejected requests count as well, but they never extend a window. `POST /webhooks/stripe` and `/actuator/health` are never limited.

| Limit | Requests | Counted per | Default | `app.rate-limits` key |
| --- | --- | --- | --- | --- |
| Login | `POST /auth/login` | IP | 20 per minute | `login-per-ip` |
| Failed login | `POST /auth/login` with a wrong email or password | email, trimmed and lowercased | 5 per 15 minutes | `failed-login-per-email` |
| Register | `POST /auth/register` | IP | 10 per 10 minutes | `register-per-ip` |
| Refresh | `POST /auth/refresh` | IP | 60 per minute | `refresh-per-ip` |
| Everything else | any other request | IP | 300 per minute | `api-per-ip` |
| Password change | `POST /me/password` | user | 5 per 15 minutes | `password-change-per-user` |
| Checkout | `POST /checkout` | user | 10 per minute | `checkout-per-user` |
| Data requests | `POST /me/data-requests` | user | 5 per hour | `data-request-per-user` |
| Uploads | `PUT /me/avatar` and `POST /admin/uploads`, one shared count | user | 20 per 10 minutes | `upload-per-user` |

Each key takes `{ limit, window }`, for example `login-per-ip: { limit: 20, window: 1m }`.

Once an email has 5 failed logins in its window, every login for that email answers 429 until the window ends. That holds for the right password too, and from any IP.

Over a limit the response is 429 with the usual `Problem` body (`status: 429`, `title: "Too Many Requests"`, `detail: "Too many requests"`, `code: 1007`) and `Retry-After: <seconds>`, the time left in the window rounded up to whole seconds.

The client IP is the TCP peer address. With `server.forward-headers-strategy: native`, Tomcat replaces it with the `X-Forwarded-For` client only when the peer is an internal proxy: loopback, `10/8`, `172.16/12`, `192.168/16`, `169.254/16`, `100.64/10`, `fc00::/7` or `fe80::/10`. A caller on loopback, such as an e2e run, can send `X-Forwarded-For: 203.0.113.7` to count as a separate client. A request whose bearer token is invalid or expired is answered 401 before it is counted.

## Shared shapes

```ts
type Page<T> = { content: T[]; page: number; size: number; totalElements: number; totalPages: number };
type CategoryRef = { id: string; name: string; slug: string };
type Category = CategoryRef & { description: string | null; imageUrl: string | null; position: number; parentId: string | null; productCount: number; children: Category[] };

type ProductSummary = {
  id: string; slug: string; name: string; priceCents: number; currency: string; stock: number;
  lowStock: boolean;                  // 0 < stock ≤ 5, the same threshold the admin low-stock list uses
  imageUrl: string | null;            // first image
  category: CategoryRef;              // always the top-level category
  subcategory: CategoryRef | null;    // set when the product sits in a subcategory
};
type ProductDetail = ProductSummary & {
  description: string; images: string[]; attributes: Record<string, string>;
  layout: Layout;                     // resolved: product override, else the global layout
};
type AdminProduct = ProductDetail & {
  categoryId: string; active: boolean;
  layoutOverride: Layout | null;      // raw override; null means "use global"
  createdAt: string; updatedAt: string;
};
type ProductInput = {
  name: string; slug?: string /* derived from name when blank */; description: string;
  priceCents: number; currency: string; stock: number; categoryId: string;
  images: string[]; attributes: Record<string, string>; active: boolean; layoutOverride: Layout | null;
};

type CartLine = { product: ProductSummary; quantity: number; lineTotalCents: number };
type Cart = { items: CartLine[]; subtotalCents: number; currency: string; itemCount: number };

type OrderStatus = 'PENDING_PAYMENT' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'PARTIALLY_REFUNDED' | 'REFUNDED';
type OrderSummary = { id: string; number: number; status: OrderStatus; totalCents: number; currency: string; itemCount: number; customerEmail: string; createdAt: string };
type Address = { name: string; line1: string; line2: string | null; city: string; state: string | null; postalCode: string; country: string };
type Refund = { id: string; amountCents: number; status: 'PENDING' | 'SUCCEEDED' | 'FAILED'; reason: string | null; restock: boolean; createdAt: string };
type OrderDetail = OrderSummary & {
  items: { productId: string | null; productName: string; imageUrl: string | null; unitPriceCents: number; quantity: number }[];
  subtotalCents: number; refundedCents: number; shippingAddress: Address | null; paidAt: string | null;
  refunds: Refund[]; customer: { id: string; email: string; firstName: string; lastName: string };
  refundableCents: number;            // total − settled refunds − pending refunds, 0 when the status allows no refund
  allowedTransitions: OrderStatus[];  // the statuses staff may move this order to by hand
  restocked: boolean;                 // the order's items went back to stock after a refund
};

type Card = { id: string; brand: string; last4: string; expMonth: number; expYear: number };
type DataRequest = { id: string; type: 'EXPORT' | 'DELETE'; status: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED'; downloadUrl: string | null; createdAt: string; completedAt: string | null };
```

## Public catalog (no auth)

| Method | Path | Notes |
| --- | --- | --- |
| GET | `/categories` | Tree of top-level categories with `children`, ordered by `position`, then name |
| GET | `/products` | Query: `category` (slug, includes its subcategories), `subcategory` (slug), `q` (keyword over name and description, case-insensitive), `minPrice`, `maxPrice` (cents), `inStock` (bool), `sort` = `newest` (default) \| `price_asc` \| `price_desc` \| `name_asc`, `page` (0-based), `size` (default 24, max 100). Active products only. → `Page<ProductSummary>` |
| GET | `/products/{slug}` | → `ProductDetail` (404 when inactive) |
| GET | `/products/{slug}/related?limit=4` | Same subcategory first, then same category → `ProductSummary[]` |

## Customer (any signed-in user)

| Method | Path | Body | Response |
| --- | --- | --- | --- |
| GET | `/me` | | `User` |
| PATCH | `/me` | `{firstName, lastName}` | `User` |
| POST | `/me/password` | `{currentPassword, newPassword}` | 204 |
| PUT | `/me/avatar` | multipart `file` (jpeg/png/webp, ≤ 5 MB) | `User` |
| GET | `/me/cards` | | `Card[]` (Stripe payment methods of the user's Stripe customer) |
| POST | `/me/cards/setup-intent` | | `{clientSecret, publishableKey}`. The website confirms it with Stripe.js: an Address Element in billing mode plus the Payment Element, sending the account email and `allow_redisplay: always`. Checkout only offers a saved card that has a billing name, email and address and `allow_redisplay: always`. |
| DELETE | `/me/cards/{paymentMethodId}` | | 204 (detaches; 404 when it isn't the user's) |
| GET | `/me/data-requests` | | `DataRequest[]` |
| POST | `/me/data-requests` | `{type: 'EXPORT' \| 'DELETE'}` | 202 `DataRequest`. Processed asynchronously. EXPORT writes a JSON file (profile, orders, wishlist, cart) to `exports/` and exposes a presigned `downloadUrl` (24 h). DELETE anonymizes the profile (name, email, avatar), revokes every refresh token, detaches cards and soft-deletes the user. Orders stay for accounting, tied to the anonymized user. |
| GET | `/wishlist` | | `ProductSummary[]` |
| PUT | `/wishlist/{productId}` | | 204, idempotent |
| DELETE | `/wishlist/{productId}` | | 204, idempotent |
| GET | `/cart` | | `Cart` |
| PUT | `/cart/items/{productId}` | `{quantity}` (0 removes; capped at stock, 409 code 5001 when over stock) | `Cart` |
| DELETE | `/cart/items/{productId}` | | `Cart` |
| POST | `/cart/merge` | `{items: {productId, quantity}[]}` | `Cart`. The website sends its guest (localStorage) cart right after login. Quantities add up, capped at stock. |
| POST | `/checkout` | | `{orderId, checkoutUrl}`. Creates a `PENDING_PAYMENT` order from the cart and reserves its stock in the same transaction (409 when empty or out of stock), then a Stripe Checkout Session (mode payment, cards only, Adaptive Pricing off, expires after 31 minutes (Stripe refuses an `expires_at` under 30 minutes from its own clock, so the extra minute absorbs latency and clock skew), the user's Stripe customer so saved cards show, shipping address collection, `metadata.orderId`). Cancelling or expiring the order releases the reserved stock. `success_url` = `WEBSITE_URL/checkout/success?order={orderId}`, `cancel_url` = `WEBSITE_URL/cart`. |
| GET | `/orders` | `page`, `size` | `Page<OrderSummary>` (own orders) |
| GET | `/orders/{id}` | | `OrderDetail` (404 when it isn't the user's) |

## Stripe webhook

`POST /webhooks/stripe` is public and verifies the `Stripe-Signature` header with `STRIPE_WEBHOOK_SECRET`, which the API requires at startup. Events arrive in the API version stripe-java is pinned to (`stripe listen --latest` in development). It inserts the event id into `stripe_events` first and returns 200 without acting when the id was already there. Handled events:

| Event | Effect |
| --- | --- |
| `checkout.session.completed` (payment_status `paid`) | Order → `PAID`; set `paid_at`, payment intent id, shipping address from `collected_information.shipping_details`; clear the user's cart. A payment for an order that is no longer payable is refunded in full automatically. |
| `checkout.session.expired` | `PENDING_PAYMENT` order → `CANCELLED`, reserved stock released |
| `charge.refunded` / `refund.updated` | Match refunds by `stripe_refund_id`: `SUCCEEDED` adds to `refunded_cents`, and the order becomes `REFUNDED` when fully refunded, otherwise `PARTIALLY_REFUNDED`. `FAILED` marks the refund failed. |

Every transition is guarded by the current status, so replays and out-of-order delivery converge.

## Admin (`ADMIN` or `MANAGER`; users section `ADMIN` only)

| Method | Path | Notes |
| --- | --- | --- |
| GET | `/admin/stats` | `{revenueCents, ordersCount, paidOrdersCount, customersCount, revenueByDay: {date, revenueCents}[] /* last 30 days */, recentOrders: OrderSummary[] /* 8 */, lowStock: ProductSummary[] /* stock ≤ 5 */}`. Revenue counts paid orders minus refunds. |
| GET | `/admin/products` | `q`, `category` (id), `active`, `page`, `size`, `sort` (as public) → `Page<AdminProduct>` |
| GET | `/admin/products/{id}` | `AdminProduct` |
| POST | `/admin/products` | `ProductInput` → 201 `AdminProduct`. A currency other than the store currency is 400 code 4006. |
| PUT | `/admin/products/{id}` | `ProductInput & { expectedStock: number }` → `AdminProduct`. `expectedStock` is the stock the form loaded. The save changes stock by `stock − expectedStock` atomically, so units reserved by checkouts in the meantime are kept. A change that would take stock below zero is 409 code 4008. |
| DELETE | `/admin/products/{id}` | 204, soft delete |
| POST | `/admin/uploads` | multipart `file` (image, ≤ 5 MB) → `{url}` under `public/products/` |
| GET | `/admin/categories` | `Category[]` tree |
| POST | `/admin/categories` | `{name, slug?, description, parentId, imageUrl, position}` → 201 `Category`. A parent must be top-level (400 code 4003). |
| PUT | `/admin/categories/{id}` | same body → `Category` |
| DELETE | `/admin/categories/{id}` | 204; 409 code 4004 when it still has products or subcategories |
| GET | `/admin/settings/product-layout` | `Layout` |
| PUT | `/admin/settings/product-layout` | `Layout` → `Layout` |
| GET | `/admin/orders` | `status`, `q` (order number or customer email), `page`, `size` → `Page<OrderSummary>` |
| GET | `/admin/orders/{id}` | `OrderDetail` |
| PATCH | `/admin/orders/{id}/status` | `{status}`. Allowed transitions are PAID → SHIPPED → DELIVERED, plus PENDING_PAYMENT → CANCELLED. Anything else is 409 code 6002. → `OrderDetail` |
| POST | `/admin/orders/{id}/refunds` | `{amountCents, reason, restock}` → 201 `Refund` (`PENDING`). `restock` is required: when true, the order's items go back to stock once Stripe confirms this refund, at most once per order. Only PAID, SHIPPED, DELIVERED or PARTIALLY_REFUNDED orders qualify, and the amount must be ≤ `refundableCents` (409 code 6003). The webhook settles it. When Stripe rejects the refund it is `FAILED` and the call answers 502 code 6004. When the outcome is unknown (timeout, network) it stays `PENDING` and the API retries it with the same idempotency key until Stripe answers. |
| GET | `/admin/users` | `q`, `role`, `page`, `size` → `Page<User>` (ADMIN) |
| POST | `/admin/users` | `{firstName, lastName, email, password, role}` → 201 `User` (ADMIN) |
| PATCH | `/admin/users/{id}` | `{role?, active?}` → `User` (ADMIN; an admin can't demote or deactivate themselves) |

## Product page layout

The global layout lives in `settings.product_layout`. A product's `layoutOverride` replaces it whole. The website renders whatever `ProductDetail.layout` it receives.

```ts
type Layout = { blocks: Block[] };            // 1..20 blocks, ids unique
type Block = { id: string; width: 'full' | 'half'; type: BlockType; props: Props[BlockType] };
type BlockType = 'gallery' | 'buyBox' | 'description' | 'specs' | 'richText' | 'banner' | 'related' | 'trustBadges';
type Props = {
  gallery: { style: 'carousel' | 'grid' };
  buyBox: { showStock: boolean; showWishlist: boolean };
  description: { title?: string };
  specs: { title?: string };
  richText: { title?: string; body: string };                       // plain text, newlines kept
  banner: { text: string; tone: 'info' | 'success' | 'warning' | 'accent' };
  related: { title?: string; limit: number };                       // 1..12
  trustBadges: { items: string[] };
};
```

Rendering rule: a 12-column grid. `full` spans 12 columns. `half` spans 6 when the layout container is ≥ 900px wide (a container query, so the admin preview pane behaves like the page) and 12 below, so two consecutive halves sit side by side. The website skips unknown block types. The backend rejects unknown types or widths, a missing id, and more than 20 blocks (400 code 4005).
