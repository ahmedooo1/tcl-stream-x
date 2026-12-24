/**
 * End-to-end check of a built edition in real Chrome, loaded from file:// like on the TV, driven only
 * with remote keys (arrows, OK, Back). Network is mocked: a generated playlist of N entries, the
 * Internet Archive and ESPN answers. Writes screenshots and measured times.
 *
 *   node tools/e2e.mjs [samsung|lg] [entries] [outDir]
 *
 * This is not a test on a TV: the TV engine, its memory and its video decoder are not involved.
 */
import { chromium } from 'playwright-core';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const edition = process.argv[2] ?? 'samsung';
const N = Number(process.argv[3] ?? 200000);
const out = resolve(process.argv[4] ?? resolve(ROOT, 'docs/screenshots'));
mkdirSync(out, { recursive: true });

function playlist(n) {
  const groupsLive = ['FR | Info', 'FR | Sport', 'AR | News', 'AR | Divertissement', 'UK | Sport', 'DE | Kino', 'TR | Haber', 'ES | Deportes'];
  const parts = ['#EXTM3U url-tvg="http://big.example/guide.xml"\n'];
  for (let i = 1; i <= n; i++) {
    const r = i % 10;
    if (r < 6) {
      const g = groupsLive[i % groupsLive.length];
      parts.push(`#EXTINF:-1 tvg-id="ch${i}" tvg-logo="http://img.example/${i}.png" group-title="${g}",Chaîne ${i} HD\nhttp://cdn.example/live/${i}.m3u8\n`);
    } else if (r < 8) {
      parts.push(`#EXTINF:-1 tvg-logo="http://img.example/m${i}.jpg" group-title="VOD | ${i % 2 ? 'Action' : 'Comédie'}",Film ${i} (19${50 + (i % 50)})\nhttp://cdn.example/movie/${i}.mp4\n`);
    } else {
      const show = Math.floor(i / 40);
      parts.push(`#EXTINF:-1 group-title="Séries | ${show % 2 ? 'Drame' : 'Animation'}",Série ${show} S0${1 + (i % 3)}E${String(i % 24).padStart(2, '0')}\nhttp://cdn.example/series/${i}.mkv\n`);
    }
  }
  return parts.join('');
}

const metrics = { edition, entries: N, engine: 'Chrome (file://), not a TV' };

// A short test picture for the films (VP9 in WebM, which every Chrome build decodes), made with
// ffmpeg when it is installed; without it the player screenshot shows the playback error panel.
let sample = null;
try {
  const f = resolve(out, '.sample.webm');
  if (!existsSync(f)) execFileSync('ffmpeg', ['-v', 'error', '-f', 'lavfi', '-i', 'testsrc2=size=960x540:rate=25', '-t', '12', '-c:v', 'libvpx-vp9', '-deadline', 'realtime', '-b:v', '800k', '-y', f]);
  sample = readFileSync(f);
} catch { sample = null; }
metrics.sampleVideo = sample ? 'ffmpeg testsrc2 (VP9)' : 'none';
const browser = await chromium.launch({ executablePath: process.env.CHROME ?? '/usr/bin/google-chrome', args: ['--allow-file-access-from-files'] });
// bypassCSP only lets the harness evaluate its own checks; the app itself runs under its CSP.
// The walkthrough reads French texts: the TV language is French (the app follows the TV's language).
const page = await browser.newPage({ viewport: { width: 1920, height: 1080 }, bypassCSP: true, locale: 'fr-FR' });
const errors = [];
page.on('pageerror', (e) => errors.push(String(e)));

// Playwright tries the most recently added route first: the catch-all goes in first.
await page.route('https://**', (r) => r.abort());
const body = playlist(N);
metrics.playlistBytes = body.length;
await page.route('http://big.example/**', (r) => r.fulfill({ status: 200, contentType: 'audio/x-mpegurl', body, headers: { 'access-control-allow-origin': '*' } }));
await page.route('http://img.example/**', (r) => r.abort());
await page.route('http://cdn.example/**', (r) => (sample && r.request().url().includes('/movie/')
  ? r.fulfill({ status: 200, contentType: 'video/webm', body: sample, headers: { 'access-control-allow-origin': '*', 'accept-ranges': 'none' } })
  : r.abort()));
await page.route('https://archive.org/**', (r) => {
  const u = r.request().url();
  const json = u.includes('advancedsearch')
    ? { response: { docs: Array.from({ length: 12 }, (_, i) => ({ identifier: `pd_${i}`, title: `Classique ${i + 1}`, year: 1925 + i, description: i === 0 ? 'Film muet restauré, domaine public.' : undefined })) } }
    : { files: [{ name: 'film.mp4', format: 'h.264', original: 'film.mpeg', length: '4200' }, { name: 'film.fr.srt' }] };
  return r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(json), headers: { 'access-control-allow-origin': '*' } });
});
await page.route('https://site.api.espn.com/**', (r) => {
  const u = r.request().url();
  if (!u.includes('/fra.1/')) return r.fulfill({ status: 500, body: 'mock' });
  const d = u.split('dates=')[1];
  const today = new Date(); const td = `${today.getFullYear()}${String(today.getMonth() + 1).padStart(2, '0')}${String(today.getDate()).padStart(2, '0')}`;
  const ev = { id: d + '1', date: `${d.slice(0, 4)}-${d.slice(4, 6)}-${d.slice(6)}T20:00Z`, competitions: [{ status: { type: { state: d === td ? 'in' : 'pre', shortDetail: "62'" } }, venue: { fullName: 'Parc des Princes' },
    competitors: [{ homeAway: 'home', score: '2', team: { shortDisplayName: 'Paris SG' } }, { homeAway: 'away', score: '1', team: { shortDisplayName: 'Marseille' } }] }] };
  return r.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ leagues: [{ name: 'Ligue 1 (simulation)' }], events: [ev] }), headers: { 'access-control-allow-origin': '*' } });
});

const key = async (k, n = 1, wait = 120) => { for (let i = 0; i < n; i++) { await page.keyboard.press(k); await page.waitForTimeout(wait); } };
const T0 = Date.now();
const log = (m) => console.error(`${((Date.now() - T0) / 1000).toFixed(1)}s ${m}`);
const shot = (name) => { log(name); return page.screenshot({ path: resolve(out, `${edition}-${name}.png`) }); };
const focusedText = () => page.evaluate(() => document.querySelector('.focused')?.textContent?.trim().slice(0, 80) ?? null);
/** Opens a section from the rail: Left until the rail has the focus, then Up / Down to the entry. */
const SECTIONS = ['home', 'live', 'movies', 'series', 'sports', 'animation', 'local', 'search', 'playlists', 'settings'];
async function goSection(route) {
  // The rail is on the leading side: left in French, right in Arabic.
  const toRail = (await page.evaluate(() => document.documentElement.dir)) === 'rtl' ? 'ArrowRight' : 'ArrowLeft';
  for (let i = 0; i < 8; i++) {
    if (await page.evaluate(() => !!document.querySelector('#rail .focused'))) break;
    await key(toRail);
  }
  const at = await page.evaluate(() => document.querySelector('#rail .focused')?.getAttribute('data-k'));
  if (at == null) throw new Error(`rail not reached (focus: ${await focusedText()}, active: ${await page.evaluate(() => document.activeElement?.tagName)})`);
  for (let i = 0; i < 12; i++) {
    const cur = await page.evaluate(() => document.querySelector('#rail .focused')?.getAttribute('data-k'));
    if (cur === route) break;
    await key(SECTIONS.indexOf(route) > SECTIONS.indexOf(cur) ? 'ArrowDown' : 'ArrowUp', 1, 160);
  }
  const final = await page.evaluate(() => document.querySelector('#rail .focused')?.getAttribute('data-k'));
  if (final !== route) throw new Error(`rail: wanted ${route}, at ${final}`);
  await key('Enter', 1, 700);
}

await page.goto('file://' + resolve(ROOT, 'dist', edition === 'samsung' ? 'samsung' : 'lg', 'index.html'));
await page.waitForTimeout(1500);
await shot('01-home');

// Import the big playlist through the Playlists screen, with the remote only.
await goSection('playlists');
await page.waitForTimeout(400);
for (let i = 0; i < 6 && !(await focusedText())?.includes('URL'); i++) await key('ArrowDown');
await key('Enter', 1, 400);
await key('Enter', 1, 200); // OK on the field: the TV keyboard opens
await page.keyboard.type('http://big.example/list.m3u');
await key('ArrowDown');
await key('Enter', 1, 400);
await key('Enter', 1, 200);
await page.keyboard.type('Grande liste');
await key('ArrowDown');
const t0 = Date.now();
await key('Enter', 1, 100);
await page.waitForFunction(() => /importées|échec/.test(document.querySelector('.screen')?.textContent ?? ''), null, { timeout: 900000, polling: 500 });
metrics.importStatus = await page.evaluate(() => document.querySelector('.screen .status')?.textContent ?? '');
metrics.importMs = Date.now() - t0;
await shot('02-playlists');

// Live: open, list, scroll far down, filter by country.
await goSection('live');
await page.waitForTimeout(1200);
const t1 = Date.now();
await shot('03-live');
await key('ArrowRight', 2);
for (let i = 0; i < 60; i++) await page.keyboard.press('ArrowDown');
await page.waitForTimeout(400);
metrics.scroll60RowsMs = Date.now() - t1;
await shot('04-live-scrolled');

// Hold OK on a channel: the long-press menu (favourite, lock the channel, lock its category).
// One keydown and no repeat, as a Samsung remote sends while OK is held.
await page.keyboard.down('Enter');
await page.waitForTimeout(800);
await page.keyboard.up('Enter');
await page.waitForTimeout(400);
metrics.holdMenu = await page.evaluate(() => Array.from(document.querySelectorAll('.dialog .buttons .row')).map((r) => r.textContent.trim()));
await shot('04b-live-menu');
await key('Escape', 1, 300);

metrics.liveFocused = await focusedText();

// Holding Down past the loaded pages (120 rows a page): rows still loading take the focus, so it keeps going.
for (let i = 0; i < 200; i++) await page.keyboard.press('ArrowDown');
await page.waitForTimeout(1500);
metrics.deepFocus = await page.evaluate(() => { const f = document.querySelector('.focused'); const w = f?.closest('[data-i]'); return { index: w ? Number(w.dataset.i) : null, text: f?.textContent.replace(/\s+/g, ' ').trim().slice(0, 40) ?? null }; });

// Search inside the category: the count and the rows follow the field.
await page.evaluate(() => { const i = document.querySelector('.lfilter'); i.value = 'chaine 12'; i.dispatchEvent(new Event('input')); });
await page.waitForTimeout(1200);
metrics.liveFilter = await page.evaluate(() => ({ count: document.querySelector('.lhead .t-mono')?.textContent, firstRows: Array.from(document.querySelectorAll('.clist .row')).slice(0, 3).map((r) => r.textContent.replace(/\s+/g, ' ').trim()) }));
await shot('04c-live-filter');
await page.evaluate(() => { const i = document.querySelector('.lfilter'); i.value = ''; i.dispatchEvent(new Event('input')); });
await page.waitForTimeout(1200);

// Country / language strip above the list.
await key('ArrowUp', 70, 15);
await page.waitForTimeout(300);
await key('ArrowUp', 2);
const strip = await page.evaluate(() => Array.from(document.querySelectorAll('.rstrip .chip')).map((c) => c.textContent?.trim()));
metrics.regions = strip;
await key('ArrowRight');
await key('Enter', 1, 800);
await shot('05-live-region');
metrics.regionTitle = await page.evaluate(() => document.querySelector('.lhead')?.textContent?.replace(/\s+/g, ' ').trim());

// Films: start page with the user's rows and public-domain rows.
await key('Escape', 1, 400);
await goSection('movies');
await page.waitForTimeout(2500);
await shot('06-movies');

// Series: M3U episodes grouped by show.
await goSection('series');
await page.waitForTimeout(800);
await page.waitForTimeout(1500);
await shot('07a-series-start');
metrics.seriesFocusBefore = await page.evaluate(() => { const f = document.querySelector('.focused'); return f ? `${f.closest('#rail') ? 'rail' : f.closest('.secs') ? 'secs' : f.closest('.content') ? 'content' : 'other'}: ${f.textContent.trim().slice(0, 40)}` : null; });
for (let i = 0; i < 4 && !(await page.evaluate(() => !!document.querySelector('.secs .focused'))); i++) await key('ArrowLeft');
for (let i = 0; i < 20 && !(await focusedText())?.includes('Drame'); i++) await key('ArrowDown');
metrics.seriesSection = await focusedText();
await key('Enter', 1, 2500);
await shot('07-series-shows');

// Search over everything.
await goSection('search');
await key('Enter', 1, 200);
const t2 = Date.now();
await page.keyboard.type(`chaine ${N - 5}`);
await page.waitForFunction(() => document.querySelectorAll('.res .row').length > 0, null, { timeout: 120000 });
metrics.searchMs = Date.now() - t2;
metrics.searchResults = await page.evaluate(() => document.querySelectorAll('.res .row').length);
await shot('08-search');

// Settings.
await key('Escape');
await goSection('settings');
await page.waitForTimeout(600);
await shot('09-settings');

// Player: a film of the playlist, its bar, then the options panel (▲ on films).
await goSection('movies');
await page.waitForTimeout(800);
for (let i = 0; i < 4 && !(await page.evaluate(() => !!document.querySelector('.secs .focused'))); i++) await key('ArrowLeft');
for (let i = 0; i < 6 && !(await focusedText())?.includes('Action'); i++) await key('ArrowDown');
await key('Enter', 1, 1200);
await key('ArrowDown', 1, 300); // sort chips first (as on Android), then the first title
metrics.filmFocused = await focusedText();
await key('Enter', 1, 4000);
metrics.playerState = await page.evaluate(() => { const v = document.querySelector('#video video'); return v ? { time: Math.round(v.currentTime), paused: v.paused, w: v.videoWidth } : null; });
await shot('10-player');
await key('ArrowUp', 1, 800);
await shot('11-player-options');
await key('Escape', 2, 600);

// Sports hub with a simulated schedule.
await goSection('sports');
await page.waitForTimeout(2500);
await shot('12-sports');

// Animation: the kids groups of the playlist and the public-domain cartoons.
await goSection('animation');
await page.waitForTimeout(2500);
await shot('12a-animation');

// Mes fichiers, then the exit question from the start page (Back), answered "stay".
await goSection('local');
await page.waitForTimeout(800);
await shot('15-local');
await goSection('home');
await page.waitForTimeout(800);
await key('Escape', 1, 600);
await shot('16-exit');
metrics.exitFocused = await focusedText();
await key('Enter', 1, 600);

// Arabic, right to left.
await goSection('settings');
await page.waitForTimeout(500);
// One "Langue" row opens the list of languages (a dropdown); Arabic is picked in it.
for (let i = 0; i < 4 && !(await focusedText())?.includes('Langue'); i++) await key('ArrowDown');
await key('Enter', 1, 500);
metrics.langChoices = await page.evaluate(() => Array.from(document.querySelectorAll('.dialog .buttons .row')).map((r) => r.textContent.trim()));
await shot('12b-language-list');
for (let i = 0; i < 8 && !(await focusedText())?.includes('العربية'); i++) await key('ArrowDown');
await key('Enter', 1, 1200);
metrics.dir = await page.evaluate(() => document.documentElement.dir);
await goSection('home');
await page.waitForTimeout(1500);
await shot('13-home-ar');
await goSection('live');
await page.waitForTimeout(1500);
await shot('14-live-ar');

metrics.pageErrors = errors;
metrics.heapMB = await page.evaluate(() => Math.round(((performance).memory?.usedJSHeapSize ?? 0) / 1048576));
writeFileSync(resolve(out, `${edition}-metrics.json`), JSON.stringify(metrics, null, 2));
console.log(JSON.stringify(metrics, null, 2));
await browser.close();
if (errors.length) process.exit(1);
