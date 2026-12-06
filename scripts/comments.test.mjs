import { test } from 'node:test';
import assert from 'node:assert/strict';
import { findComments, stripComments } from './comments.mjs';

const texts = (path, src) => findComments(path, src).map(([s, e]) => src.slice(s, e));

test('ignores comment markers inside strings, templates and regex', () => {
  const src = "const u = 'https://x.y'; const t = `a ${ b /* not */ ? '//' : 1 } //c`; const r = /\\/\\//g; // real\n";
  assert.deepEqual(texts('a.ts', src), ['/* not */', '// real']);
});

test('java text blocks and char literals are not comments', () => {
  const src = 'String s = """\n  {"u": "http://a"} // no\n  """; char c = \'/\'; /** doc */ int x; // yes\n';
  assert.deepEqual(texts('A.java', src), ['/** doc */', '// yes']);
});

test('svelte markup, script and style', () => {
  const src = '<script lang="ts">\n  // a\n  const x = 1;\n</script>\n<!-- b -->\n<p>http://x</p>\n<style>\n  /* c */ p { color: red; }\n</style>\n';
  assert.deepEqual(texts('A.svelte', src), ['// a', '<!-- b -->', '/* c */']);
});

test('hash comments keep shebangs and urls with fragments', () => {
  const src = '#!/bin/sh\n# drop\necho "#keep" a#b # tail\n';
  assert.deepEqual(texts('x.sh', src), ['# drop', '# tail']);
});

test('sql dashes outside strings', () => {
  assert.deepEqual(texts('a.sql', "SELECT '--x' -- y\n/* z */"), ['-- y', '/* z */']);
});

test('strip removes whole comment lines and trailing comments', () => {
  const src = 'a();\n  // gone\nb(); // tail\n\n\n\nc();\n';
  assert.equal(stripComments(src, findComments('a.ts', src)), 'a();\nb();\n\nc();\n');
});
