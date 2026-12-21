// Parental lock of single channels (long-press menu): lists skip them without breaking paging.
import 'fake-indexeddb/auto';
import { IDBFactory } from 'fake-indexeddb';
import { beforeEach, describe, expect, it } from 'vitest';
import { Db, openDb } from '@shared/storage/db';
import { Vault } from '@shared/security/vault';
import { Importer } from '@shared/core/importer';
import { ContentKind } from '@shared/core/m3u';
import { CHANNEL_LOCK_PREFIX, type Channel, type Playlist } from '@shared/storage/model';
import { lineup } from '@shared/ui/lineup';

let db: Db;
let p: Playlist;
let all: Channel[];

beforeEach(async () => {
  db = new Db(await openDb(new IDBFactory(), 'locks'));
  let s = '#EXTM3U\n';
  for (let i = 1; i <= 300; i++) s += `#EXTINF:-1 group-title="${i % 2 ? 'Sport' : 'News'}",Ch ${i}\nhttp://h.example/live/${i}.ts\n`;
  p = await new Importer(db, new Vault(db)).importM3u('T', { chunks: async (push) => push(s) });
  all = await db.channelsOf(p, ContentKind.LIVE, null, 0, 1000);
});

async function pages(hidden: Set<string>, group: string | null, size: number): Promise<{ total: number; names: string[] }> {
  const lu = await lineup(db, p, ContentKind.LIVE, group, null, hidden);
  const names: string[] = [];
  for (let o = 0; o < lu.total; o += size) names.push(...(await lu.load(o, size)).map((c) => c.name));
  return { total: lu.total, names };
}

describe('single-channel locks', () => {
  it('removes locked channels from the whole section, page after page', async () => {
    const locked = [all[0], all[37], all[38], all[120], all[299]];
    const hidden = new Set(locked.map((c) => CHANNEL_LOCK_PREFIX + c.channelKey));
    const want = all.filter((c) => !locked.includes(c)).map((c) => c.name);
    for (const size of [7, 50, 120]) expect(await pages(hidden, null, size)).toEqual({ total: 295, names: want });
  });

  it('works inside one category and together with a locked category', async () => {
    const sport = all.filter((c) => c.groupTitle === 'Sport');
    const locked = [sport[3], sport[60]];
    const keys = locked.map((c) => CHANNEL_LOCK_PREFIX + c.channelKey);
    const inGroup = await pages(new Set(keys), 'Sport', 25);
    expect(inGroup.total).toBe(148);
    expect(inGroup.names).toEqual(sport.filter((c) => !locked.includes(c)).map((c) => c.name));
    // News locked as a category, two Sport channels locked one by one.
    const both = await pages(new Set([...keys, 'News']), null, 33);
    expect(both).toEqual(inGroup);
  });
});
