#!/usr/bin/env node
// B-28: render one reference PNG per artboard of the frozen design project.
//
//   node scripts/design-references.mjs [--check] [--only <glob>] [--chrome <binary>]
//
// The project (reference/design/project/, unchanged from the owner's download) draws its artboards
// live: each screen page lists its states, and support.js mounts a window per artboard with React.
// This script serves the snapshot from a loopback server and opens each screen page in headless
// Chrome at device scale 1, so a CSS pixel is a dp, as viddik captures:
//
// - the three scripts support.js loads from unpkg come from reference/design/vendor/, byte for byte
//   the files its SRI hashes name, and every other request off the loopback server is refused, so a
//   render reads nothing from the network;
// - fonts are toon-core's own files (reference/design/fonts/), the Latin faces under their families
//   and each role's Cyrillic face at the kit's scale and weight (research D16) — the departure from
//   the project's pisar-base.css, whose Cyrillic faces are not the kit's;
// - motion is reduced, which the kit answers with its resting poses, and before the capture the
//   kit's clock is stopped at one value, so a spinner or a cross-fade is drawn the same every run.
//
// Each artboard's box (W x H, as pisar-pages.js gives it) is written to reference/design/references/
// as <id>.png, named as the design README's coverage table names it. --check renders into a
// temporary directory and fails on any PNG that differs from the committed one, or is missing.
// Node 24 has WebSocket and fetch, so the DevTools protocol needs no dependency.

import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { createServer } from 'node:http';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { extname, join, normalize, resolve, sep } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';

const ROOT = resolve(import.meta.dirname, '..');
const DESIGN = join(ROOT, 'reference/design');
const PROJECT = join(DESIGN, 'project');
const FONTS = join(DESIGN, 'fonts');
const VENDOR = join(DESIGN, 'vendor');
const DEPARTURES = join(DESIGN, 'departures');
const OUT = join(DESIGN, 'references');

const SCREENS = ['Library', 'Recording', 'Meeting', 'Speakers', 'Settings', 'Onboarding', 'MenuBar'];
const EXPECTED = 189; // the design README: 41 states in three themes, 22 of them also at 960 x 600
const VIEWPORT = { width: 1400, height: 1000 };
// The kit's clock while the references are drawn, in ms: past every cross-fade the reduced motion
// starts, and a multiple of every period the project's scripts divide the clock by — 100 (a boil
// frame), 800 (the caret), 1000 (spinners), 1200 (the record pulse, the indeterminate bar), 2200 and
// 2500 (idle breathing) — so whatever still loops is drawn at its phase 0.
const CLOCK = 1_320_000_000;

// toon-core's faces (ToonFontFamilies.kt in toon-ui): each role's Latin face, and the Cyrillic face
// behind it at `scale` times its size (CSS size-adjust) and at the weight the kit asks of it.
const CYRILLIC = 'U+0400-052F,U+1C80-1C8F,U+2DE0-2DFF,U+A640-A69F';
const ROLES = [
  { family: 'Shrikhand', latin: 'shrikhand_regular.ttf', cyrillic: 'rubik_italic_wght.ttf', scale: 52.9 / 52.0, weights: [400], wght: () => 900 },
  { family: 'Figtree', latin: 'figtree_wght.ttf', cyrillic: 'onest_wght.ttf', scale: 50.0 / 52.7, weights: ['300 900'], wght: null },
  { family: 'Titan One', latin: 'titan_one_regular.ttf', cyrillic: 'nunito_wght.ttf', scale: 58.0 / 49.7, weights: [400], wght: () => 1000 },
  { family: 'Fredoka', latin: 'fredoka_wdth_wght.ttf', cyrillic: 'nunito_wght.ttf', scale: 51.1 / 49.7, weights: [300, 400, 500, 600, 700, 800, 900], wght: (w) => Math.min(1000, w + 200) },
];

function facesCss(base) {
  return ROLES.flatMap((r) => r.weights.flatMap((w) => {
    const latin = `@font-face{font-family:"${r.family}";src:url("${base}/fonts/${r.latin}");font-weight:${w}}`;
    const variation = r.wght ? `;font-variation-settings:"wght" ${r.wght(w)}` : '';
    const cyrillic = `@font-face{font-family:"${r.family}";src:url("${base}/fonts/${r.cyrillic}");font-weight:${w};size-adjust:${(r.scale * 100).toFixed(4)}%;unicode-range:${CYRILLIC}${variation}}`;
    return [latin, cyrillic];
  })).join('\n');
}

const TYPES = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.png': 'image/png', '.ttf': 'font/ttf', '.md': 'text/markdown; charset=utf-8', '.json': 'application/json' };

// Serves /project/ and /fonts/; the project's pisar-base.css is answered by the departure's copy.
function serve() {
  const server = createServer((req, res) => {
    const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
    let file = null;
    if (path === '/project/pisar-base.css') file = join(DEPARTURES, 'pisar-base.css');
    else if (path.startsWith('/project/')) file = join(PROJECT, path.slice('/project/'.length));
    else if (path.startsWith('/fonts/')) file = join(FONTS, path.slice('/fonts/'.length));
    file = file && normalize(file);
    const inside = file && [PROJECT, FONTS, DEPARTURES].some((d) => file.startsWith(d + sep));
    if (!inside || !existsSync(file) || !statSync(file).isFile()) { res.writeHead(404); res.end(); return; }
    res.writeHead(200, { 'content-type': TYPES[extname(file)] ?? 'application/octet-stream', 'cache-control': 'no-store' });
    res.end(readFileSync(file));
  });
  return new Promise((ok) => server.listen(0, '127.0.0.1', () => ok(server)));
}

class Cdp {
  constructor(ws) {
    this.ws = ws; this.id = 0; this.pending = new Map(); this.listeners = [];
    ws.addEventListener('message', (event) => {
      const msg = JSON.parse(event.data);
      if (msg.id && this.pending.has(msg.id)) {
        const { ok, fail } = this.pending.get(msg.id); this.pending.delete(msg.id);
        msg.error ? fail(new Error(`${msg.error.message} ${msg.error.data ?? ''}`)) : ok(msg.result);
      } else for (const l of [...this.listeners]) l(msg);
    });
  }
  send(method, params = {}, sessionId) {
    const id = ++this.id;
    this.ws.send(JSON.stringify({ id, method, params, sessionId }));
    return new Promise((ok, fail) => this.pending.set(id, { ok, fail }));
  }
  once(method, sessionId) {
    return new Promise((ok) => {
      const l = (msg) => { if (msg.method === method && msg.sessionId === sessionId) { this.listeners.splice(this.listeners.indexOf(l), 1); ok(msg.params); } };
      this.listeners.push(l);
    });
  }
}

function chromeBinary(flag) {
  const candidates = [flag, process.env.CHROME_BIN, '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', '/usr/bin/google-chrome', '/usr/bin/chromium'];
  const found = candidates.find((c) => c && existsSync(c));
  if (!found) throw new Error('no Chrome: pass --chrome <binary> or set CHROME_BIN');
  return found;
}

async function launch(chrome) {
  const profile = mkdtempSync(join(tmpdir(), 'pisar-refs-'));
  const proc = spawn(chrome, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`,
    '--force-device-scale-factor=1', '--hide-scrollbars', '--disable-gpu', '--disable-lcd-text', '--no-first-run', '--no-default-browser-check', 'about:blank'], { stdio: 'ignore' });
  const portFile = join(profile, 'DevToolsActivePort');
  for (let i = 0; i < 100 && !existsSync(portFile); i++) await sleep(100);
  const [port, path] = readFileSync(portFile, 'utf8').trim().split('\n');
  const ws = new WebSocket(`ws://127.0.0.1:${port}${path}`);
  await new Promise((ok, fail) => { ws.onopen = ok; ws.onerror = fail; });
  const version = (await fetch(`http://127.0.0.1:${port}/json/version`).then((r) => r.json())).Browser;
  const exited = new Promise((ok) => proc.once('exit', ok));
  return { cdp: new Cdp(ws), version, close: async () => { ws.close(); proc.kill(); await exited; rmSync(profile, { recursive: true, force: true, maxRetries: 5 }); } };
}

// The answer to a request leaving the loopback server: a vendored script, the faces, or a refusal.
function offline(url, base) {
  const u = new URL(url);
  if (u.hostname === 'unpkg.com') {
    const file = normalize(join(VENDOR, 'unpkg.com', decodeURIComponent(u.pathname)));
    if (file.startsWith(join(VENDOR, 'unpkg.com') + sep) && existsSync(file)) return { body: readFileSync(file), type: 'text/javascript; charset=utf-8' };
  }
  if (u.hostname === 'fonts.googleapis.com') return { body: Buffer.from(facesCss(base)), type: 'text/css; charset=utf-8' };
  return null;
}

const debug = (...a) => { if (process.env.PISAR_REFS_DEBUG) console.error(new Date().toISOString().slice(11, 23), ...a); };

const until = async (what, check, timeoutMs = 30000) => {
  const end = Date.now() + timeoutMs;
  while (Date.now() < end) { if (await check()) return; await sleep(100); }
  throw new Error(`timed out: ${what}`);
};

// Renders every artboard of one screen page into `dir`; returns the ids written.
async function renderScreen(cdp, screen, base, dir, only) {
  const { targetId } = await cdp.send('Target.createTarget', { url: 'about:blank' });
  const { sessionId } = await cdp.send('Target.attachToTarget', { targetId, flatten: true });
  const problems = [];
  const eval_ = async (expression, awaitPromise = false) => {
    const r = await cdp.send('Runtime.evaluate', { expression, awaitPromise, returnByValue: true }, sessionId);
    if (r.exceptionDetails) throw new Error(`${screen}: ${r.exceptionDetails.exception?.description ?? r.exceptionDetails.text}`);
    return r.result.value;
  };
  const onEvent = async (msg) => {
    if (msg.sessionId !== sessionId) return;
    if (msg.method === 'Runtime.exceptionThrown') problems.push(msg.params.exceptionDetails.exception?.description ?? msg.params.exceptionDetails.text);
    if (msg.method === 'Fetch.requestPaused') {
      const { requestId, request } = msg.params;
      if (request.url.startsWith(base + '/')) { await cdp.send('Fetch.continueRequest', { requestId }, sessionId); return; }
      const answer = offline(request.url, base);
      if (answer) {
        await cdp.send('Fetch.fulfillRequest', { requestId, responseCode: 200, responseHeaders: [{ name: 'content-type', value: answer.type }, { name: 'access-control-allow-origin', value: '*' }], body: answer.body.toString('base64') }, sessionId);
      } else {
        problems.push(`refused ${request.url}`);
        await cdp.send('Fetch.failRequest', { requestId, errorReason: 'BlockedByClient' }, sessionId);
      }
    }
  };
  // Waits until nothing in the page changes for `ms`; past 20 s, names what kept changing.
  const quiet = async (what, ms) => {
    const r = await eval_(`new Promise((ok) => {
      const seen = new Map(), name = (n) => { const e = n.nodeType === 1 ? n : n.parentElement; let s = '', x = e; for (let i = 0; x && i < 3; i++, x = x.parentElement) s = x.tagName.toLowerCase() + (s ? '>' + s : ''); return (e.closest('[id]')?.id ?? '?') + ' ' + s; };
      let t = setTimeout(done, ${ms}); const give = setTimeout(() => { o.disconnect(); clearTimeout(t); ok([...seen].sort((a, b) => b[1] - a[1]).slice(0, 8)); }, 20000);
      const o = new MutationObserver((list) => { for (const m of list) seen.set(name(m.target), (seen.get(name(m.target)) || 0) + 1); clearTimeout(t); t = setTimeout(done, ${ms}); });
      function done() { o.disconnect(); clearTimeout(give); ok(null); }
      o.observe(document.body, { subtree: true, childList: true, attributes: true, characterData: true });
    })`, true);
    if (r) throw new Error(`${what}: the page never settles; most changed: ${r.map(([k, n]) => `${k} x${n}`).join(', ')}`);
  };
  cdp.listeners.push(onEvent);
  try {
    await cdp.send('Page.enable', {}, sessionId);
    await cdp.send('Runtime.enable', {}, sessionId);
    await cdp.send('Fetch.enable', { patterns: [{ urlPattern: '*' }] }, sessionId);
    await cdp.send('Emulation.setDeviceMetricsOverride', { ...VIEWPORT, deviceScaleFactor: 1, mobile: false }, sessionId);
    await cdp.send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }, { name: 'prefers-color-scheme', value: 'light' }] }, sessionId);
    const loaded = cdp.once('Page.loadEventFired', sessionId);
    await cdp.send('Page.navigate', { url: `${base}/project/${screen}.dc.html` }, sessionId);
    await loaded;

    await until(`${screen}: the page list`, () => eval_(`!!(window.PISAR_PAGES && window.PISAR_PAGES[${JSON.stringify(screen)}])`));
    const boards = await eval_(`window.PISAR_PAGES[${JSON.stringify(screen)}].states.flatMap(s => s.boards.map(b => ({ id: b.id, W: b.W, H: b.H })))`);
    const box = (id) => `document.getElementById(${JSON.stringify(id)})?.children[1]`;
    await until(`${screen}: every artboard's frame`, () => eval_(`${JSON.stringify(boards.map((b) => b.id))}.every(id => ${box('id').replace('"id"', 'id')})`));

    // Mount: each artboard mounts its window when it nears the viewport, one every 180 ms.
    for (const b of boards) {
      await eval_(`(() => { const e = document.getElementById(${JSON.stringify(b.id)}); window.scrollTo(0, e.getBoundingClientRect().top + scrollY - 40); })()`);
      await until(`${b.id}: mounted`, () => eval_(`(${box(b.id)})?.children.length > 0`));
      debug(`${b.id} mounted`);
    }
    await eval_('document.fonts.ready.then(() => true)', true);
    // Stop the kit's clock, so what still draws at every frame draws the same frame, and wait for the
    // windows' own loading to finish; then move the clock past every cross-fade that loading started
    // and redraw every component at that one moment.
    const clock = (t) => eval_(`(() => { const K = window.ToonKit; K.slow = 0; K.clock = ${t}; window.dispatchEvent(new Event('toon-theme')); return true; })()`);
    await clock(0);
    await quiet(`${screen}: mounted`, 1000);
    await clock(CLOCK);
    await eval_('document.fonts.ready.then(() => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(() => r(true)))))', true);
    await quiet(`${screen}: the clock stopped`, 600);

    const written = [];
    for (const b of boards) {
      if (only && !only.test(b.id)) continue;
      // Every capture takes the same way to its artboard — from the top of the page — so what the
      // compositor kept from the previous one cannot differ between a full run and a partial one.
      await eval_('new Promise((r) => { window.scrollTo(0, 0); requestAnimationFrame(() => requestAnimationFrame(() => r(true))); })', true);
      const r = await eval_(`(() => { const e = ${box(b.id)}; window.scrollTo(0, e.getBoundingClientRect().top + scrollY - 40); const q = e.getBoundingClientRect(); return { x: q.left + scrollX, y: q.top + scrollY, w: q.width, h: q.height }; })()`);
      if (r.w !== b.W || r.h !== b.H) throw new Error(`${b.id}: its box is ${r.w} x ${r.h}, the page says ${b.W} x ${b.H}`);
      await eval_('new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(() => r(true))))', true);
      const shot = await cdp.send('Page.captureScreenshot', { format: 'png', clip: { x: r.x, y: r.y, width: b.W, height: b.H, scale: 1 }, captureBeyondViewport: false }, sessionId);
      writeFileSync(join(dir, `${b.id}.png`), Buffer.from(shot.data, 'base64'));
      written.push(b);
    }
    if (problems.length) throw new Error(`${screen}:\n  ${[...new Set(problems)].join('\n  ')}`);
    return written;
  } finally {
    cdp.listeners.splice(cdp.listeners.indexOf(onEvent), 1);
    await cdp.send('Target.closeTarget', { targetId });
  }
}

function args(argv) {
  const out = { check: false, only: null, chrome: null, screens: SCREENS };
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '--check') out.check = true;
    else if (argv[i] === '--screen') out.screens = [argv[++i]];
    else if (argv[i] === '--only') out.only = new RegExp('^' + argv[++i].replace(/[.+^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '.*').replace(/\?/g, '.') + '$');
    else if (argv[i] === '--chrome') out.chrome = argv[++i];
    else throw new Error(`unknown argument ${argv[i]}`);
  }
  return out;
}

const sha = (file) => createHash('sha256').update(readFileSync(file)).digest('hex');

async function main() {
  const opt = args(process.argv.slice(2));
  const dir = opt.check ? mkdtempSync(join(tmpdir(), 'pisar-refs-check-')) : OUT;
  mkdirSync(dir, { recursive: true });
  const server = await serve();
  const base = `http://127.0.0.1:${server.address().port}`;
  const chrome = await launch(chromeBinary(opt.chrome));
  let all = [];
  try {
    for (const screen of opt.screens) {
      const t0 = Date.now();
      const done = await renderScreen(chrome.cdp, screen, base, dir, opt.only);
      console.log(`${screen.padEnd(11)} ${String(done.length).padStart(3)} artboards  ${((Date.now() - t0) / 1000).toFixed(1)} s`);
      all = all.concat(done);
    }
  } finally {
    await chrome.close();
    server.close();
  }
  const partial = opt.only || opt.screens !== SCREENS;
  if (!partial && all.length !== EXPECTED) throw new Error(`${all.length} artboards rendered, the design README lists ${EXPECTED}`);
  if (opt.check) {
    const bad = all.filter((b) => !existsSync(join(OUT, `${b.id}.png`)) || sha(join(OUT, `${b.id}.png`)) !== sha(join(dir, `${b.id}.png`)));
    const extra = partial ? [] : readdirSync(OUT).filter((f) => f.endsWith('.png') && !all.some((b) => `${b.id}.png` === f));
    if (bad.length || extra.length) {
      console.error(`differ from the committed references: ${bad.map((b) => b.id).join(', ') || 'none'}; committed but not drawn: ${extra.join(', ') || 'none'}`);
      console.error(`this run's drawings are kept in ${dir}`);
      process.exit(1);
    }
    rmSync(dir, { recursive: true, force: true });
    console.log(`${all.length} references identical to the committed ones (${chrome.version})`);
  } else {
    if (!partial) {
      const manifest = { chrome: chrome.version, clock: CLOCK, viewport: VIEWPORT, references: all.map((b) => ({ id: b.id, w: b.W, h: b.H, sha256: sha(join(OUT, `${b.id}.png`)) })) };
      writeFileSync(join(DESIGN, 'references.json'), JSON.stringify(manifest, null, 2) + '\n');
    }
    console.log(`${all.length} references written to ${OUT} (${chrome.version})`);
  }
}

main().catch((e) => { console.error(e.message); process.exit(1); });
