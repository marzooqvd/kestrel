# Frontend

A pnpm workspace. Every folder directly under `frontend/` is a package (`packages: ['*']`), so a new app only needs its own folder.

| Package | Folder | What it is |
| --- | --- | --- |
| `@shop/ui` | `design-system/` | Kestrel design tokens, base styles, Svelte 5 components, `ProductLayout`. Its `src/routes` is a showcase of every component. |
| `@shop/api` | `api/` | Contract types from `docs/contract.md` and `createApiClient`. |
| `website` | `website/` | The storefront, a SvelteKit SPA on :5173. `pnpm --filter website dev` against the API on :8080; `pnpm --filter website screenshots` rewrites `website/screenshots/*.png` from fixtures. |
| `admin` | `admin/` | The admin dashboard, a SvelteKit SPA on :5174. `pnpm --filter admin dev` against the API on :8080; `pnpm --filter admin screenshots` drives it against contract-shaped fixtures and rewrites `admin/screenshots/*.png`. |

Both packages export TypeScript and Svelte source, so there is no build step to run before an app's `dev`.

```sh
pnpm install
pnpm -r check        # svelte-check and tsc
pnpm -r test         # vitest (the ui tests run in headless Chromium: pnpm exec playwright install chromium)
pnpm -r build
pnpm --filter @shop/ui dev          # showcase on :5173
pnpm --filter @shop/ui screenshots  # rewrites design-system/screenshots/*.png
```

## Using them from an app

SvelteKit 3 dropped the `$lib` alias. Apps map `#lib/*` to `./src/lib/*` with `"imports"` in `package.json` and import with the file extension: `import { api } from '#lib/api.ts'`.

Add the packages to the app's `package.json`, plus `@lucide/svelte` if the app uses icons itself (pnpm doesn't expose transitive dependencies):

```json
"dependencies": { "@shop/ui": "workspace:*", "@shop/api": "workspace:*", "@lucide/svelte": "^1.88.0" }
```

Import the styles once, in the root layout, and render one `Toaster`:

```svelte
<!-- src/routes/+layout.svelte -->
<script lang="ts">
	import '@shop/ui/styles.css';
	import { Toaster } from '@shop/ui';
	let { children } = $props();
</script>

{@render children()}
<Toaster />
```

Components and helpers come from the package root:

```svelte
<script lang="ts">
	import { Button, Field, Input, Price, toast, formatMoney } from '@shop/ui';
	import Plus from '@lucide/svelte/icons/plus'; // per-icon imports keep dev fast
</script>

<Field label="Email" error={errors.email}><Input type="email" bind:value={email} /></Field>
<Button loading={saving} onclick={save}><Plus size={16} /> Add product</Button>
```

Create one API client per app and restore the session on load:

```ts
// src/lib/api.ts
import { createApiClient } from '@shop/api';
export const api = createApiClient({ baseUrl: '/api' }); // the admin uses '/admin-api'

// root +layout.svelte or +layout.ts
const user = await api.restoreSession(); // null when signed out
api.onAuthChange((user) => { /* null after logout or a failed refresh: send to login */ });
```

Errors are `ApiError` with `status`, the `problem` body, and `fieldErrors` keyed by field for forms:

```ts
try { await api.register(input); } catch (e) { if (e instanceof ApiError) errors = e.fieldErrors; }
```

## Design rules

- Components read semantic tokens only (`--color-text`, `--color-accent`, `--space-4`, `--radius-lg`, ...), defined in `design-system/src/lib/styles/tokens.css`. Use the same tokens in app CSS. A dark theme is a second block that remaps the semantic layer.
- Global helpers: `.k-container` (page width and gutters), `.k-display` (Fraunces display type), `.k-sr-only`.
- Type: Geist for UI, Fraunces for headlines and large prices. One rust accent; status colors only for status.

## ProductLayout

```svelte
<ProductLayout {product} {related} {inWishlist} onAddToCart={(qty) => cart.add(product.id, qty)} onToggleWishlist={toggle} />
```

- Renders `product.layout.blocks` on a 12-column grid and skips block types it doesn't know. `onAddToCart` may return a promise; the buy box shows a spinner until it settles.
- Halves sit side by side when the layout itself is at least 900px wide. It is a container query, so the admin preview follows the preview pane's width.
- Admin preview: pass the draft as `product={{ ...product, layout: draft }}` and `productHref={() => '#'}`. Each block's wrapper carries `data-block-id` and `data-block-type` for selection outlines. `blockComponents` lists the block types.
- With a sticky site header, set `--product-sticky-top` on a parent to the header height plus a gap so the sticky buy box clears it.
