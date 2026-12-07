import { spawn } from 'node:child_process';

const suites = ['smoke', 'ui', 'admin', 'account', 'browsers', 'races', 'faults', 'ratelimit'];
const rows = [];

for (const suite of suites) {
  console.log(`\n━━ ${suite}.mjs`);
  const started = Date.now();
  const { code, out } = await new Promise((resolve) => {
    const child = spawn(process.execPath, [`${suite}.mjs`], { cwd: import.meta.dirname, env: process.env });
    let out = '';
    child.stdout.on('data', (d) => ((out += d), process.stdout.write(d)));
    child.stderr.on('data', (d) => ((out += d), process.stderr.write(d)));
    child.on('close', (code) => resolve({ code, out }));
  });
  rows.push({
    suite,
    result: code === 0 ? 'PASSED' : 'FAILED',
    passed: out.match(/^✓/gm)?.length ?? 0,
    failed: out.match(/^✗/gm)?.length ?? (code === 0 ? 0 : 1),
    seconds: Math.round((Date.now() - started) / 1000),
  });
}

console.log('\nSummary');
console.table(rows);
process.exit(rows.every((r) => r.result === 'PASSED') ? 0 : 1);
