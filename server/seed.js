// Uploads the books in seed/*.md to the library: node seed.js  (needs ADMIN_TOKEN; API_URL optional)
// Format: "key: value" header lines (title, tags, summary), a line "---", then the text.
'use strict';
const fs = require('fs');
const path = require('path');
const api = process.env.API_URL || 'https://velthar-api.taymaerz.de';
const token = process.env.ADMIN_TOKEN;
if (!token) { console.error('ADMIN_TOKEN missing'); process.exit(1); }
(async () => {
  const dir = path.join(__dirname, 'seed');
  for (const f of fs.readdirSync(dir).filter(f => f.endsWith('.md')).sort()) {
    const [head, ...rest] = fs.readFileSync(path.join(dir, f), 'utf8').split(/\n---\n/);
    const meta = Object.fromEntries(head.split('\n').map(l => l.match(/^(\w+):\s*(.*)$/)).filter(Boolean).map(m => [m[1], m[2].trim()]));
    const body = { title: meta.title, author: 'Velthar-Bibliothek', tags: (meta.tags || '').split(','), summary: meta.summary || '', lang: 'de',
      license: 'Eigene Zusammenfassung für Velthar', source: 'velthar', text: rest.join('\n---\n') };
    const r = await fetch(api + '/v1/admin/library', { method: 'POST', headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    const j = await r.json();
    console.log(r.status, f, j.passages ? `${j.passages} passages` : JSON.stringify(j));
  }
})();
