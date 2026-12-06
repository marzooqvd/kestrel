<script lang="ts">
	import { IconButton, Spinner, toast } from '@shop/ui';
	import ArrowLeft from '@lucide/svelte/icons/arrow-left';
	import ArrowRight from '@lucide/svelte/icons/arrow-right';
	import ImagePlus from '@lucide/svelte/icons/image-plus';
	import X from '@lucide/svelte/icons/x';
	import { api } from '#lib/api.ts';
	import { errorMessage } from '#lib/resource.svelte.ts';

	let { images = $bindable(), error }: { images: string[]; error?: string } = $props();

	let input: HTMLInputElement;
	let uploading = $state(0);

	async function upload(files: FileList | null) {
		for (const file of files ?? []) {
			if (file.size > 5 * 1024 * 1024) {
				toast.error(`${file.name} is too large`, 'Images can be up to 5 MB.');
				continue;
			}
			uploading++;
			try {
				const { url } = await api.admin.upload(file);
				images = [...images, url];
			} catch (e) {
				toast.error(`Couldn’t upload ${file.name}`, errorMessage(e));
			} finally {
				uploading--;
			}
		}
		input.value = '';
	}

	function move(from: number, to: number) {
		const next = images.toSpliced(from, 1);
		next.splice(to, 0, images[from]!);
		images = next;
	}
</script>

<div class="images">
	<ul role="list" class="grid">
		{#each images as src, i (src + i)}
			<li class="tile">
				<img {src} alt="Image {i + 1} of {images.length}" />
				{#if i === 0}<span class="cover">Cover</span>{/if}
				<div class="tools">
					<IconButton icon={ArrowLeft} label="Move image {i + 1} earlier" size="sm" variant="secondary" disabled={i === 0} onclick={() => move(i, i - 1)} />
					<IconButton
						icon={ArrowRight}
						label="Move image {i + 1} later"
						size="sm"
						variant="secondary"
						disabled={i === images.length - 1}
						onclick={() => move(i, i + 1)}
					/>
					<IconButton icon={X} label="Remove image {i + 1}" size="sm" variant="secondary" onclick={() => (images = images.toSpliced(i, 1))} />
				</div>
			</li>
		{/each}
		{#each { length: uploading }, i (i)}
			<li class="tile pending"><Spinner label="Uploading" /></li>
		{/each}
		<li>
			<button type="button" class="add" onclick={() => input.click()}>
				<ImagePlus size={20} aria-hidden="true" />
				<span>Upload</span>
			</button>
		</li>
	</ul>
	<input bind:this={input} type="file" accept="image/jpeg,image/png,image/webp,image/gif" multiple hidden onchange={(e) => upload(e.currentTarget.files)} />
	<p class={error ? 'error' : 'subtle'}>{error ?? 'JPEG, PNG or WebP up to 5 MB. The first image is the cover.'}</p>
</div>

<style>
	.images {
		display: grid;
		gap: var(--space-2);
	}
	.grid {
		display: grid;
		grid-template-columns: repeat(auto-fill, minmax(7.5rem, 1fr));
		gap: var(--space-3);
	}
	.tile {
		position: relative;
		aspect-ratio: 1;
		overflow: hidden;
		border: 1px solid var(--color-border);
		border-radius: var(--radius-lg);
		background: var(--color-surface-muted);
	}
	.tile img {
		width: 100%;
		height: 100%;
		object-fit: cover;
	}
	.pending {
		display: grid;
		place-items: center;
		color: var(--color-text-subtle);
	}
	.cover {
		position: absolute;
		top: var(--space-1-5);
		left: var(--space-1-5);
		padding: 0 var(--space-1-5);
		border-radius: var(--radius-xs);
		background: var(--color-surface-inverse);
		color: var(--color-text-inverse);
		font-size: var(--text-2xs);
		font-weight: var(--weight-semibold);
		line-height: 1.6;
	}
	.tools {
		position: absolute;
		inset: auto var(--space-1-5) var(--space-1-5);
		display: flex;
		justify-content: center;
		gap: var(--space-1);
		opacity: 0;
		transition: opacity var(--duration-fast) var(--ease-out);
	}
	/* Revealed on hover, and whenever keyboard focus is inside the tile. */
	.tile:hover .tools,
	.tile:focus-within .tools {
		opacity: 1;
	}
	@media (hover: none) {
		.tools {
			opacity: 1;
		}
	}
	.add {
		display: grid;
		place-content: center;
		justify-items: center;
		gap: var(--space-1);
		width: 100%;
		aspect-ratio: 1;
		border: 1px dashed var(--color-border-strong);
		border-radius: var(--radius-lg);
		color: var(--color-text-muted);
		font-size: var(--text-sm);
		transition:
			border-color var(--duration-fast) var(--ease-out),
			color var(--duration-fast) var(--ease-out);
	}
	.add:hover {
		border-color: var(--color-accent);
		color: var(--color-accent-text);
	}
	.error {
		color: var(--color-danger-text);
		font-size: var(--text-xs);
	}
</style>
