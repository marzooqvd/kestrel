import type {
	AdminOrderQuery,
	AdminProduct,
	AdminProductQuery,
	AdminStats,
	AdminUserInput,
	AdminUserPatch,
	AdminUserQuery,
	AuthResponse,
	Card,
	Cart,
	CartMergeItem,
	Category,
	CategoryInput,
	CheckoutSession,
	DataRequest,
	DataRequestType,
	Layout,
	LoginInput,
	OrderDetail,
	OrderStatus,
	OrderSummary,
	Page,
	PageQuery,
	Problem,
	ProductDetail,
	ProductInput,
	ProductQuery,
	ProductSummary,
	Refund,
	RegisterInput,
	SetupIntent,
	User
} from './types';

export class ApiError extends Error {
	readonly status: number;
	readonly problem: Problem;

	constructor(problem: Problem) {
		super(problem.detail || problem.title);
		this.name = 'ApiError';
		this.status = problem.status;
		this.problem = problem;
	}

	/** Validation messages keyed by field name, for wiring into form fields. */
	get fieldErrors(): Record<string, string> {
		return Object.fromEntries((this.problem.errors ?? []).map((e) => [e.field, e.message]));
	}
}

export const isUnreachable = (e: unknown) => e instanceof TypeError || (e instanceof ApiError && e.status >= 500);

export type ApiClientOptions = { baseUrl: string; fetch?: typeof fetch };
export type AuthListener = (user: User | null) => void;
export type ApiClient = ReturnType<typeof createApiClient>;

type Query = Record<string, string | number | boolean | null | undefined>;
type RequestOptions = { body?: unknown; query?: Query };
type Session = { accessToken: string; user: User };

export function createApiClient({ baseUrl, fetch: fetchImpl = (...args) => fetch(...args) }: ApiClientOptions) {
	let session: Session | null = null;
	let refreshing: Promise<boolean> | null = null;
	const listeners = new Set<AuthListener>();

	function setSession(next: Session | null) {
		session = next;
		for (const listener of listeners) listener(next?.user ?? null);
	}

	function setUser(user: User): User {
		if (session) setSession({ ...session, user });
		return user;
	}

	function send(method: string, path: string, { body, query }: RequestOptions, token?: string) {
		const headers = new Headers({ Accept: 'application/json' });
		if (token) headers.set('Authorization', `Bearer ${token}`);
		let payload: BodyInit | undefined;
		if (body instanceof FormData) payload = body;
		else if (body !== undefined) {
			headers.set('Content-Type', 'application/json');
			payload = JSON.stringify(body);
		}
		return fetchImpl(baseUrl + path + toSearch(query), {
			method,
			headers,
			body: payload,
			credentials: 'include'
		});
	}

	const acrossTabs = <T>(task: () => Promise<T>): Promise<T> =>
		globalThis.navigator?.locks ? navigator.locks.request(`shop-refresh:${baseUrl}`, task) : task();

	async function doRefresh(): Promise<boolean> {
		const res = await acrossTabs(() => send('POST', '/auth/refresh', {}));
		if (res.status === 401 || res.status === 204) {
			setSession(null);
			return false;
		}
		if (!res.ok) throw new ApiError(await readProblem(res));
		const auth = (await res.json()) as AuthResponse;
		setSession({ accessToken: auth.accessToken, user: auth.user });
		return true;
	}

	/** Every caller during one refresh shares the same in-flight request. */
	function refresh(): Promise<boolean> {
		refreshing ??= doRefresh().finally(() => {
			refreshing = null;
		});
		return refreshing;
	}

	async function request<T>(method: string, path: string, options: RequestOptions = {}): Promise<T> {
		const token = session?.accessToken;
		let res = await send(method, path, options, token);
		if (res.status === 401 && !path.startsWith('/auth/')) {
			// If another request already refreshed while this one was in flight, retrying is enough.
			const retry = session?.accessToken !== token || (await refresh());
			if (retry) res = await send(method, path, options, session?.accessToken);
		}
		if (!res.ok) throw new ApiError(await readProblem(res));
		const text = await res.text();
		return (text ? JSON.parse(text) : undefined) as T;
	}

	async function authenticate(path: string, body: LoginInput | RegisterInput): Promise<User> {
		const auth = await request<AuthResponse>('POST', path, { body });
		setSession({ accessToken: auth.accessToken, user: auth.user });
		return auth.user;
	}

	const get = <T>(path: string, query?: Query) => request<T>('GET', path, { query });
	const post = <T>(path: string, body?: unknown) => request<T>('POST', path, { body });
	const put = <T>(path: string, body?: unknown) => request<T>('PUT', path, { body });
	const patch = <T>(path: string, body?: unknown) => request<T>('PATCH', path, { body });
	const del = (path: string) => request<void>('DELETE', path);

	return {
		/** Restores the session from the refresh cookie. Call once on page load. Resolves to null when signed out. */
		async restoreSession(): Promise<User | null> {
			await refresh();
			return session?.user ?? null;
		},
		login: (input: LoginInput) => authenticate('/auth/login', input),
		register: (input: RegisterInput) => authenticate('/auth/register', input),
		async logout(): Promise<void> {
			await post<void>('/auth/logout');
			setSession(null);
		},
		getUser: (): User | null => session?.user ?? null,
		/** Called with the user after every sign-in, refresh and profile update, and with null on sign-out. */
		onAuthChange(listener: AuthListener): () => void {
			listeners.add(listener);
			return () => listeners.delete(listener);
		},

		catalog: {
			categories: () => get<Category[]>('/categories'),
			products: (query: ProductQuery = {}) => get<Page<ProductSummary>>('/products', query),
			product: (slug: string) => get<ProductDetail>(`/products/${enc(slug)}`),
			related: (slug: string, limit = 4) =>
				get<ProductSummary[]>(`/products/${enc(slug)}/related`, { limit })
		},

		me: {
			get: () => get<User>('/me'),
			update: (input: { firstName: string; lastName: string }) =>
				patch<User>('/me', input).then(setUser),
			changePassword: (input: { currentPassword: string; newPassword: string }) =>
				post<void>('/me/password', input),
			uploadAvatar: (file: Blob) => put<User>('/me/avatar', fileForm(file)).then(setUser),
			cards: () => get<Card[]>('/me/cards'),
			createSetupIntent: () => post<SetupIntent>('/me/cards/setup-intent'),
			deleteCard: (paymentMethodId: string) => del(`/me/cards/${enc(paymentMethodId)}`),
			dataRequests: () => get<DataRequest[]>('/me/data-requests'),
			createDataRequest: (type: DataRequestType) => post<DataRequest>('/me/data-requests', { type })
		},

		wishlist: {
			list: () => get<ProductSummary[]>('/wishlist'),
			add: (productId: string) => put<void>(`/wishlist/${enc(productId)}`),
			remove: (productId: string) => del(`/wishlist/${enc(productId)}`)
		},

		cart: {
			get: () => get<Cart>('/cart'),
			/** Quantity 0 removes the line. Over stock is a 409 with code 5001. */
			setQuantity: (productId: string, quantity: number) =>
				put<Cart>(`/cart/items/${enc(productId)}`, { quantity }),
			remove: (productId: string) => request<Cart>('DELETE', `/cart/items/${enc(productId)}`),
			merge: (items: CartMergeItem[]) => post<Cart>('/cart/merge', { items })
		},

		/** Creates a pending order and returns the Stripe Checkout URL to redirect to. */
		checkout: () => post<CheckoutSession>('/checkout'),

		orders: {
			list: (query: PageQuery = {}) => get<Page<OrderSummary>>('/orders', query),
			get: (id: string) => get<OrderDetail>(`/orders/${enc(id)}`)
		},

		admin: {
			stats: () => get<AdminStats>('/admin/stats'),
			products: {
				list: (query: AdminProductQuery = {}) => get<Page<AdminProduct>>('/admin/products', query),
				get: (id: string) => get<AdminProduct>(`/admin/products/${enc(id)}`),
				create: (input: ProductInput) => post<AdminProduct>('/admin/products', input),
				update: (id: string, input: ProductInput) => put<AdminProduct>(`/admin/products/${enc(id)}`, input),
				delete: (id: string) => del(`/admin/products/${enc(id)}`)
			},
			/** Uploads an image and returns its public URL. */
			upload: (file: Blob) => post<{ url: string }>('/admin/uploads', fileForm(file)),
			categories: {
				list: () => get<Category[]>('/admin/categories'),
				create: (input: CategoryInput) => post<Category>('/admin/categories', input),
				update: (id: string, input: CategoryInput) => put<Category>(`/admin/categories/${enc(id)}`, input),
				delete: (id: string) => del(`/admin/categories/${enc(id)}`)
			},
			productLayout: {
				get: () => get<Layout>('/admin/settings/product-layout'),
				update: (layout: Layout) => put<Layout>('/admin/settings/product-layout', layout)
			},
			orders: {
				list: (query: AdminOrderQuery = {}) => get<Page<OrderSummary>>('/admin/orders', query),
				get: (id: string) => get<OrderDetail>(`/admin/orders/${enc(id)}`),
				setStatus: (id: string, status: OrderStatus) =>
					patch<OrderDetail>(`/admin/orders/${enc(id)}/status`, { status }),
				refund: (id: string, input: { amountCents: number; reason: string | null }) =>
					post<Refund>(`/admin/orders/${enc(id)}/refunds`, input)
			},
			users: {
				list: (query: AdminUserQuery = {}) => get<Page<User>>('/admin/users', query),
				create: (input: AdminUserInput) => post<User>('/admin/users', input),
				update: (id: string, input: AdminUserPatch) => patch<User>(`/admin/users/${enc(id)}`, input)
			}
		}
	};
}

const enc = encodeURIComponent;

function toSearch(query: Query | undefined): string {
	const params = new URLSearchParams();
	for (const [key, value] of Object.entries(query ?? {})) {
		if (value !== undefined && value !== null && value !== '') params.set(key, String(value));
	}
	const search = params.toString();
	return search ? `?${search}` : '';
}

function fileForm(file: Blob): FormData {
	const form = new FormData();
	form.append('file', file);
	return form;
}

async function readProblem(res: Response): Promise<Problem> {
	const text = await res.text();
	const fallback: Problem = {
		status: res.status,
		title: res.statusText || 'Request failed',
		detail: '',
		code: 0,
		timestamp: new Date().toISOString()
	};
	try {
		const body: unknown = JSON.parse(text);
		if (body && typeof body === 'object') return { ...fallback, ...body, status: res.status };
	} catch {
		// Not JSON, e.g. a proxy error page.
	}
	return { ...fallback, detail: text };
}
