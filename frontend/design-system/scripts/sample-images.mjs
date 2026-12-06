// Writes the showcase's placeholder product photos (static/samples/*.svg).
// Rerun with `node scripts/sample-images.mjs` after changing a shape or a palette.
import { mkdirSync, writeFileSync } from 'node:fs';

const out = new URL('../static/samples/', import.meta.url);
mkdirSync(out, { recursive: true });

const vessels = {
	pitcher: `<path d="M300 370 C 282 480 252 620 268 752 Q 276 806 336 810 L 464 810 Q 524 806 532 752 C 548 620 518 480 500 370 Z" fill="url(#body)"/>
		<rect x="282" y="334" width="236" height="44" rx="22" fill="url(#body)"/>
		<path d="M282 356 L 236 330 Q 226 324 238 320 L 300 334 Z" fill="url(#body)"/>
		<path d="M520 430 C 612 428 618 612 528 650" stroke="url(#body)" stroke-width="30" fill="none" stroke-linecap="round"/>`,
	mug: `<rect x="270" y="470" width="260" height="330" rx="34" fill="url(#body)"/>
		<path d="M528 540 C 630 540 630 720 528 720" stroke="url(#body)" stroke-width="32" fill="none"/>
		<ellipse cx="400" cy="474" rx="130" ry="20" fill="#000" fill-opacity="0.18"/>`,
	bowl: `<path d="M210 560 L 590 560 C 590 700 510 790 400 790 C 290 790 210 700 210 560 Z" fill="url(#body)"/>
		<ellipse cx="400" cy="560" rx="190" ry="34" fill="url(#body)"/>
		<ellipse cx="400" cy="562" rx="166" ry="24" fill="#000" fill-opacity="0.16"/>`,
	vase: `<path d="M370 300 L 430 300 L 432 400 C 540 470 560 640 500 760 Q 484 806 440 808 L 360 808 Q 316 806 300 760 C 240 640 260 470 368 400 Z" fill="url(#body)"/>
		<rect x="356" y="286" width="88" height="28" rx="14" fill="url(#body)"/>`,
	candle: `<rect x="290" y="500" width="220" height="300" rx="28" fill="url(#body)"/>
		<rect x="300" y="520" width="200" height="150" rx="10" fill="#fff" fill-opacity="0.22"/>
		<rect x="397" y="452" width="6" height="52" rx="3" fill="#2b2622"/>
		<path d="M400 380 C 430 420 426 452 400 460 C 374 452 370 420 400 380 Z" fill="#f2b45a"/>`,
	tray: `<rect x="170" y="690" width="460" height="70" rx="35" fill="url(#body)"/>
		<rect x="200" y="672" width="400" height="30" rx="15" fill="#000" fill-opacity="0.12"/>`
};

const photos = [
	['pitcher-terracotta', 'pitcher', ['#efe6da', '#e0d3c1'], ['#c86a42', '#93401f']],
	['pitcher-sand', 'pitcher', ['#e9e4dc', '#d8cfc2'], ['#e8dcc8', '#b9a688']],
	['pitcher-moss', 'pitcher', ['#e5e6dd', '#cfd2c2'], ['#7d8a62', '#4e5b39']],
	['mug-ink', 'mug', ['#e8e6e1', '#d4d0c8'], ['#3d4553', '#1f2530']],
	['bowl-oat', 'bowl', ['#efe9df', '#ded3c3'], ['#efe4d0', '#c4ad8a']],
	['vase-rust', 'vase', ['#ece2d8', '#dccbb9'], ['#b65332', '#7c3018']],
	['candle-amber', 'candle', ['#ebe5dd', '#d9cfc2'], ['#c98a3c', '#8b5a1f']],
	['tray-walnut', 'tray', ['#e9e4dc', '#d6cdbf'], ['#8a5a3a', '#5a3820']]
];

for (const [name, vessel, [bgTop, bgBottom], [lit, shade]] of photos) {
	const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 800 1000" width="800" height="1000">
	<defs>
		<linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${bgTop}"/><stop offset="1" stop-color="${bgBottom}"/></linearGradient>
		<linearGradient id="body" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="${lit}"/><stop offset="1" stop-color="${shade}"/></linearGradient>
		<radialGradient id="light" cx="0.3" cy="0.2" r="0.8"><stop offset="0" stop-color="#fff" stop-opacity="0.5"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>
		<filter id="blur"><feGaussianBlur stdDeviation="14"/></filter>
	</defs>
	<rect width="800" height="1000" fill="url(#bg)"/>
	<rect width="800" height="1000" fill="url(#light)"/>
	<rect y="770" width="800" height="230" fill="#000" fill-opacity="0.03"/>
	<ellipse cx="410" cy="812" rx="230" ry="26" fill="#3b2a1c" fill-opacity="0.22" filter="url(#blur)"/>
	<g>${vessels[vessel]}</g>
</svg>
`;
	writeFileSync(new URL(`${name}.svg`, out), svg);
}
console.log(`wrote ${photos.length} images to ${out.pathname}`);
