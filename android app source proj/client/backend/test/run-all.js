/**
 * Runs every backend suite in an isolated process.
 *
 * Isolation matters: each suite installs its own workbook and pepper, and a
 * shared process would leak state between them the way the first draft of
 * backend.test.js did.
 */
const { spawnSync } = require('child_process');
const path = require('path');

const suites = [
  ['Contract & core behaviour', 'backend.test.js'],
  ['Security / adversarial', 'security.test.js'],
  ['Client-server conformance', 'contract.test.js']
];

let totalPass = 0;
let totalFail = 0;
const results = [];

for (const [label, file] of suites) {
  const res = spawnSync(process.execPath, [path.join(__dirname, file)], { encoding: 'utf8' });
  const out = `${res.stdout || ''}${res.stderr || ''}`;
  const m = out.match(/(\d+) passed, (\d+) failed/);
  const passed = m ? parseInt(m[1], 10) : 0;
  const failed = m ? parseInt(m[2], 10) : 1;
  totalPass += passed;
  totalFail += failed;
  results.push({ label, passed, failed, out });
}

for (const r of results) {
  console.log(`\n${'#'.repeat(60)}`);
  console.log(`# ${r.label}`);
  console.log('#'.repeat(60));
  console.log(r.out.trimEnd());
}

console.log(`\n${'='.repeat(60)}`);
console.log(`  BACKEND TOTAL: ${totalPass} passed, ${totalFail} failed`);
console.log('='.repeat(60));
process.exit(totalFail > 0 ? 1 : 0);
