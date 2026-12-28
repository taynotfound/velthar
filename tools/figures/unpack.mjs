// node unpack.mjs <meshopt_decoder.mjs of the npm package meshoptimizer> <in.glb> <out.glb> : the same model without EXT_meshopt_compression
import fs from 'fs'; import { pathToFileURL } from 'url';
const [, , lib, from, to] = process.argv; const { MeshoptDecoder } = await import(pathToFileURL(lib)); await MeshoptDecoder.ready;
const b = fs.readFileSync(from), n = b.readUInt32LE(12), j = JSON.parse(b.subarray(20, 20 + n).toString()), raw = b.subarray(28 + n); const out = []; let at = 0;
for (const v of j.bufferViews) { const e = v.extensions?.EXT_meshopt_compression; let d;
  if (e) { d = new Uint8Array(e.count * e.byteStride); MeshoptDecoder.decodeGltfBuffer(d, e.count, e.byteStride, raw.subarray(e.byteOffset || 0, (e.byteOffset || 0) + e.byteLength), e.mode, e.filter); if (e.mode === 'ATTRIBUTES') v.byteStride = e.byteStride; delete v.extensions; }
  else d = raw.subarray(v.byteOffset || 0, (v.byteOffset || 0) + v.byteLength);
  v.buffer = 0; v.byteOffset = at; v.byteLength = d.length; const pad = Buffer.alloc((d.length + 3) & ~3); pad.set(d); out.push(pad); at += pad.length; }
j.buffers = [{ byteLength: at }]; for (const k of ['extensionsUsed', 'extensionsRequired']) if (j[k]) j[k] = j[k].filter(x => x !== 'EXT_meshopt_compression');
let t = Buffer.from(JSON.stringify(j)); t = Buffer.concat([t, Buffer.alloc((4 - t.length % 4) % 4, 32)]); const h = Buffer.alloc(20), g = Buffer.alloc(8);
h.write('glTF', 0); h.writeUInt32LE(2, 4); h.writeUInt32LE(28 + t.length + at, 8); h.writeUInt32LE(t.length, 12); h.write('JSON', 16); g.writeUInt32LE(at, 0); g.writeUInt32LE(0x004E4942, 4); fs.writeFileSync(to, Buffer.concat([h, t, g, ...out]));
