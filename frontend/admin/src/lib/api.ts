import { createApiClient } from '@shop/api';

/** The Vite proxy (and production reverse proxy) maps /admin-api to the API's /api. */
export const api = createApiClient({ baseUrl: '/admin-api' });
