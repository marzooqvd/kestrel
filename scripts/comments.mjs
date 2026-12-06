#!/usr/bin/env node
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';
import { extname, basename } from 'node:path';

const VENDORED = new Set(['backend/mvnw', 'backend/mvnw.cmd', 'backend/.mvn/wrapper/maven-wrapper.properties']);

const C_LIKE = { line: '//', block: ['/*', '*/'], quotes: ['"', "'", '`'] };
const JAVA = { line: '//', block: ['/*', '*/'], quotes: ['"', "'"], textBlock: true };
const CSS = { block: ['/*', '*/'], quotes: ['"', "'"] };
const SQL = { line: '--', block: ['/*', '*/'], quotes: ["'"] };
const HASH = { hash: true, quotes: ['"', "'"] };
const MARKUP = { markup: true };

function syntaxFor(path) {
  const name = basename(path);
  if (name === '.gitignore' || name === '.gitattributes' || name.endsWith('.env')) return HASH;
  switch (extname(path)) {
    case '.java': return JAVA;
    case '.ts': case '.js': case '.mjs': return C_LIKE;
    case '.css': return CSS;
    case '.sql': return SQL;
    case '.yml': case '.yaml': case '.sh': case '.properties': return HASH;
    case '.html': case '.xml': return MARKUP;
    case '.svelte': return 'svelte';
    default: return null;
  }
}

const REGEX_PRECEDERS = new Set(['(', ',', '=', ':', '[', '!', '&', '|', '?', '{', '}', ';', '+', '-', '*', '%', '<', '>', '~', '^']);

function scanCode(src, from, to, syntax, out) {
  let i = from;
  let lastSignificant = '';
  const templateDepth = [];
  while (i < to) {
    const ch = src[i];
    if (syntax.textBlock && src.startsWith('"""', i)) {
      const end = src.indexOf('"""', i + 3);
      i = end < 0 ? to : end + 3;
      lastSignificant = '"';
      continue;
    }
    if (syntax.quotes?.includes(ch)) {
      i = skipString(src, i, to, ch, templateDepth);
      lastSignificant = ch;
      continue;
    }
    if (ch === '}' && templateDepth.length && templateDepth.at(-1) === 0) {
      templateDepth.pop();
      i = skipString(src, i, to, '`', templateDepth, true);
      continue;
    }
    if (ch === '{' && templateDepth.length) templateDepth[templateDepth.length - 1]++;
    if (ch === '}' && templateDepth.length) templateDepth[templateDepth.length - 1]--;
    if (syntax.line && src.startsWith(syntax.line, i)) {
      const end = lineEnd(src, i, to);
      out.push([i, end]);
      i = end;
      continue;
    }
    if (syntax.block && src.startsWith(syntax.block[0], i)) {
      const close = src.indexOf(syntax.block[1], i + 2);
      const end = close < 0 || close >= to ? to : close + syntax.block[1].length;
      out.push([i, end]);
      i = end;
      continue;
    }
    if (syntax === C_LIKE && ch === '/' && (lastSignificant === '' || REGEX_PRECEDERS.has(lastSignificant) || /\b(return|typeof|case)$/.test(src.slice(Math.max(from, i - 7), i).trimEnd()))) {
      i = skipRegex(src, i, to);
      lastSignificant = '/';
      continue;
    }
    if (syntax.hash && ch === '#' && (i === from || /\s/.test(src[i - 1])) && !(i === 0 && src[1] === '!')) {
      const end = lineEnd(src, i, to);
      out.push([i, end]);
      i = end;
      continue;
    }
    if (!/\s/.test(ch)) lastSignificant = ch;
    i++;
  }
}

function skipString(src, i, to, quote, templateDepth, resume = false) {
  let j = resume ? i + 1 : i + 1;
  while (j < to) {
    const c = src[j];
    if (c === '\\') { j += 2; continue; }
    if (c === quote) return j + 1;
    if (quote === '`' && c === '$' && src[j + 1] === '{') {
      templateDepth.push(0);
      return j + 2;
    }
    if (quote !== '`' && c === '\n') return j;
    j++;
  }
  return to;
}

function skipRegex(src, i, to) {
  let j = i + 1;
  let inClass = false;
  while (j < to && src[j] !== '\n') {
    const c = src[j];
    if (c === '\\') { j += 2; continue; }
    if (c === '[') inClass = true;
    else if (c === ']') inClass = false;
    else if (c === '/' && !inClass) return j + 1;
    j++;
  }
  return i + 1;
}

function lineEnd(src, i, to) {
  const nl = src.indexOf('\n', i);
  return nl < 0 || nl > to ? to : nl;
}

function scanMarkup(src, from, to, out) {
  let i = from;
  while (i < to) {
    const open = src.indexOf('<!--', i);
    if (open < 0 || open >= to) return;
    const close = src.indexOf('-->', open + 4);
    const end = close < 0 ? to : close + 3;
    out.push([open, end]);
    i = end;
  }
}

function scanSvelte(src, out) {
  const blocks = [];
  const re = /<(script|style)\b[^>]*>/g;
  let m;
  while ((m = re.exec(src))) {
    const start = m.index + m[0].length;
    const end = src.indexOf(`</${m[1]}>`, start);
    blocks.push([m.index, start, end, m[1]]);
    re.lastIndex = end;
  }
  let cursor = 0;
  for (const [tagStart, start, end, kind] of blocks) {
    scanMarkup(src, cursor, tagStart, out);
    scanCode(src, start, end, kind === 'style' ? CSS : C_LIKE, out);
    cursor = end;
  }
  scanMarkup(src, cursor, src.length, out);
}

export function findComments(path, src) {
  const syntax = syntaxFor(path);
  const out = [];
  if (!syntax) return out;
  if (syntax === 'svelte') scanSvelte(src, out);
  else if (syntax.markup) scanMarkup(src, 0, src.length, out);
  else scanCode(src, 0, src.length, syntax, out);
  return out.sort((a, b) => a[0] - b[0]);
}

export function stripComments(src, ranges) {
  let result = src;
  for (const [start, end] of [...ranges].reverse()) {
    const lineStart = result.lastIndexOf('\n', start - 1) + 1;
    const nl = result.indexOf('\n', end);
    const lineStop = nl < 0 ? result.length : nl;
    const before = result.slice(lineStart, start);
    const after = result.slice(end, lineStop);
    if (!before.trim() && !after.trim()) {
      result = result.slice(0, lineStart) + result.slice(nl < 0 ? result.length : nl + 1);
    } else {
      result = result.slice(0, start).replace(/[ \t]+$/, '') + result.slice(end);
    }
  }
  return result.replace(/\n{3,}/g, '\n\n');
}

function trackedFiles() {
  return execFileSync('git', ['ls-files'], { encoding: 'utf8' }).split('\n').filter((f) => f && !VENDORED.has(f) && syntaxFor(f));
}

if (import.meta.url === `file://${process.argv[1]}`) {
  const strip = process.argv.includes('--strip');
  let total = 0;
  for (const file of trackedFiles()) {
    const src = readFileSync(file, 'utf8');
    const ranges = findComments(file, src);
    if (!ranges.length) continue;
    total += ranges.length;
    if (strip) {
      writeFileSync(file, stripComments(src, ranges));
      continue;
    }
    for (const [start, end] of ranges) {
      const line = src.slice(0, start).split('\n').length;
      console.log(`${file}:${line}: ${src.slice(start, end).replace(/\s*\n\s*/g, ' ').slice(0, 160)}`);
    }
  }
  console.error(`${total} comments${strip ? ' stripped' : ''}`);
  process.exitCode = total && !strip ? 1 : 0;
}
