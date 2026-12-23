// Turns the books of shelf.json into library files, exactly as the server would store them.
//   node shelf.js TEXT_DIR DATA_DIR     TEXT_DIR: <id>.txt from Project Gutenberg, wiki-<l>-<Book>.txt from wikibooks.py
// The result, DATA_DIR/library/*.json, goes into data/library/ on the server (then restart).
'use strict';
const fs = require('fs'), path = require('path');
const { createLibrary, stripGutenberg } = require('../../server/library.js');
const shelf = require('./shelf.json');
const [, , texts, data] = process.argv;
const lib = createLibrary(data);
for (const b of shelf.gutenberg) lib.add({ ...b, source: `https://www.gutenberg.org/ebooks/${b.id}`, license: 'Public domain (Project Gutenberg)',
  text: stripGutenberg(fs.readFileSync(path.join(texts, b.id + '.txt'), 'utf8')) });
for (const b of shelf.wikibooks) lib.add({ title: b.title, tags: b.tags, summary: b.summary, lang: b.wiki, author: 'Wikibooks-Autoren',
  source: `https://${b.wiki}.wikibooks.org/wiki/${encodeURIComponent(b.book)}`, license: 'CC BY-SA 4.0 (Wikibooks), gekürzt und als Text', text: fs.readFileSync(path.join(texts, `wiki-${b.wiki}-${b.book}.txt`), 'utf8') });
for (const b of lib.list()) console.log(b.id, String(b.passages).padStart(5), b.lang, b.title);
