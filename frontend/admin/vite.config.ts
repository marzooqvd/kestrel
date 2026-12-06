import { defineConfig } from 'vitest/config';
import adapter from '@sveltejs/adapter-static';
import { sveltekit } from '@sveltejs/kit/vite';

export default defineConfig({
	plugins: [
		sveltekit({
			compilerOptions: {
				runes: ({ filename }) =>
					filename.split(/[/\\]/).includes('node_modules') ? undefined : true
			},
			// A client-only SPA: every path serves the fallback page and the router takes over.
			adapter: adapter({ fallback: 'index.html' })
		})
	],
	server: {
		port: 5174,
		strictPort: true,
		proxy: {
			'/admin-api': {
				target: 'http://localhost:8080',
				changeOrigin: true,
				rewrite: (path) => path.replace(/^\/admin-api/, '/api'),
				// Keeps the admin refresh cookie apart from the website's, which lives on /api/auth.
				cookiePathRewrite: { '/api/auth': '/admin-api/auth' }
			}
		}
	},
	test: {
		environment: 'node',
		include: ['src/**/*.test.ts'],
		expect: { requireAssertions: true }
	}
});
