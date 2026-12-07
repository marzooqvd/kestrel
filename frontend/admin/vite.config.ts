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
				xfwd: true,
				rewrite: (path) => path.replace(/^\/admin-api/, '/api'),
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
