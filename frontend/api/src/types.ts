// Transcribed from docs/contract.md. Change the contract first, then this file.

export type Role = 'ADMIN' | 'MANAGER' | 'CUSTOMER';
export type User = {
	id: string;
	firstName: string;
	lastName: string;
	email: string;
	role: Role;
	avatarUrl: string | null;
	active: boolean;
	createdAt: string;
};
export type AuthResponse = { accessToken: string; expiresIn: number; user: User };
export type RegisterInput = { firstName: string; lastName: string; email: string; password: string };
export type LoginInput = { email: string; password: string };

export type Problem = {
	status: number;
	title: string;
	detail: string;
	code: number;
	timestamp: string;
	errors?: { field: string; message: string }[];
};

export type Page<T> = {
	content: T[];
	page: number;
	size: number;
	totalElements: number;
	totalPages: number;
};
export type PageQuery = { page?: number; size?: number };

export type CategoryRef = { id: string; name: string; slug: string };
export type Category = CategoryRef & {
	description: string | null;
	imageUrl: string | null;
	position: number;
	parentId: string | null;
	productCount: number;
	children: Category[];
};
export type CategoryInput = {
	name: string;
	slug?: string;
	description: string | null;
	parentId: string | null;
	imageUrl: string | null;
	position: number;
};

export const STORE_CURRENCY = 'usd';

export type ProductSummary = {
	id: string;
	slug: string;
	name: string;
	priceCents: number;
	currency: string;
	stock: number;
	lowStock: boolean;
	imageUrl: string | null;
	category: CategoryRef;
	subcategory: CategoryRef | null;
};
export type ProductDetail = ProductSummary & {
	description: string;
	images: string[];
	attributes: Record<string, string>;
	layout: Layout;
};
export type AdminProduct = ProductDetail & {
	categoryId: string;
	active: boolean;
	layoutOverride: Layout | null;
	createdAt: string;
	updatedAt: string;
};
export type ProductInput = {
	name: string;
	slug?: string;
	description: string;
	priceCents: number;
	currency: string;
	stock: number;
	categoryId: string;
	images: string[];
	attributes: Record<string, string>;
	active: boolean;
	layoutOverride: Layout | null;
};
export type ProductSort = 'newest' | 'price_asc' | 'price_desc' | 'name_asc';
export type ProductQuery = PageQuery & {
	category?: string;
	subcategory?: string;
	q?: string;
	minPrice?: number;
	maxPrice?: number;
	inStock?: boolean;
	sort?: ProductSort;
};
export type AdminProductQuery = PageQuery & {
	q?: string;
	/** Category id, not slug. */
	category?: string;
	active?: boolean;
	sort?: ProductSort;
};

export type CartLine = { product: ProductSummary; quantity: number; lineTotalCents: number };
export type Cart = { items: CartLine[]; subtotalCents: number; currency: string; itemCount: number };
export type CartMergeItem = { productId: string; quantity: number };

export type OrderStatus =
	| 'PENDING_PAYMENT'
	| 'PAID'
	| 'SHIPPED'
	| 'DELIVERED'
	| 'CANCELLED'
	| 'PARTIALLY_REFUNDED'
	| 'REFUNDED';
export type OrderSummary = {
	id: string;
	number: number;
	status: OrderStatus;
	totalCents: number;
	currency: string;
	itemCount: number;
	customerEmail: string;
	createdAt: string;
};
export type Address = {
	name: string;
	line1: string;
	line2: string | null;
	city: string;
	state: string | null;
	postalCode: string;
	country: string;
};
export type Refund = {
	id: string;
	amountCents: number;
	status: 'PENDING' | 'SUCCEEDED' | 'FAILED';
	reason: string | null;
	createdAt: string;
};
export type OrderItem = {
	productId: string | null;
	productName: string;
	imageUrl: string | null;
	unitPriceCents: number;
	quantity: number;
};
export type OrderDetail = OrderSummary & {
	items: OrderItem[];
	subtotalCents: number;
	refundedCents: number;
	shippingAddress: Address | null;
	paidAt: string | null;
	refunds: Refund[];
	customer: { id: string; email: string; firstName: string; lastName: string };
	refundableCents: number;
	allowedTransitions: OrderStatus[];
};
export type AdminOrderQuery = PageQuery & { status?: OrderStatus; q?: string };
export type CheckoutSession = { orderId: string; checkoutUrl: string };

export type Card = { id: string; brand: string; last4: string; expMonth: number; expYear: number };
export type SetupIntent = { clientSecret: string; publishableKey: string };
export type DataRequestType = 'EXPORT' | 'DELETE';
export type DataRequest = {
	id: string;
	type: DataRequestType;
	status: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';
	downloadUrl: string | null;
	createdAt: string;
	completedAt: string | null;
};

export type AdminStats = {
	revenueCents: number;
	ordersCount: number;
	paidOrdersCount: number;
	customersCount: number;
	revenueByDay: { date: string; revenueCents: number }[];
	recentOrders: OrderSummary[];
	lowStock: ProductSummary[];
};
export type AdminUserQuery = PageQuery & { q?: string; role?: Role };
export type AdminUserInput = RegisterInput & { role: Role };
export type AdminUserPatch = { role?: Role; active?: boolean };

// Product page layout. Block is a union keyed by `type`, so `props` always matches its type.
export type BlockProps = {
	gallery: { style: 'carousel' | 'grid' };
	buyBox: { showStock: boolean; showWishlist: boolean };
	description: { title?: string };
	specs: { title?: string };
	richText: { title?: string; body: string };
	banner: { text: string; tone: 'info' | 'success' | 'warning' | 'accent' };
	related: { title?: string; limit: number };
	trustBadges: { items: string[] };
};
export type BlockType = keyof BlockProps;
export type BlockWidth = 'full' | 'half';
export type BlockOf<T extends BlockType> = { id: string; width: BlockWidth; type: T; props: BlockProps[T] };
export type Block = { [T in BlockType]: BlockOf<T> }[BlockType];
export type Layout = { blocks: Block[] };
