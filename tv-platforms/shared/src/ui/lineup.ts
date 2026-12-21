/**
 * What a list shows (the Lineup of the Android app): one section of a playlist, optionally one
 * group, optionally one country or language, without the locked groups. Counting and paging use
 * the database indexes, so lists of 250 000 entries open at once.
 */
import type { Db } from '../storage/db';
import type { Channel, Playlist } from '../storage/model';
import { CHANNEL_LOCK_PREFIX } from '../storage/model';
import type { ContentKindCode } from '../core/m3u';

export interface Lineup { total: number; load(offset: number, limit: number): Promise<Channel[]> }

/** Groups of a section for a region (counts restricted to that region), locked ones removed. */
export function groupsFor(p: Playlist, kind: ContentKindCode, region: string | null, hidden: Set<string>): { groupTitle: string; count: number }[] {
  const all = region ? (p.regionGroups?.[kind]?.[region] ?? []) : (p.groups[kind] ?? []);
  return all.filter((g) => !hidden.has(g.groupTitle));
}

export async function lineup(db: Db, p: Playlist, kind: ContentKindCode, group: string | null, region: string | null, hidden: Set<string>): Promise<Lineup> {
  const channelLocks = [...hidden].filter((h) => h.startsWith(CHANNEL_LOCK_PREFIX));
  const groupHidden = channelLocks.length ? new Set([...hidden].filter((h) => !h.startsWith(CHANNEL_LOCK_PREFIX))) : hidden;
  const base = await groupLineup(db, p, kind, group, region, groupHidden);
  return channelLocks.length ? withoutLockedChannels(db, p, kind, group, region, groupHidden, base, channelLocks) : base;
}

/**
 * Channels and titles locked one by one (long-press menu) leave the lineup without breaking its
 * paging: their places in the full list are found once through the indexes, and every page read
 * starts after the locked places that come before it.
 */
async function withoutLockedChannels(db: Db, p: Playlist, kind: ContentKindCode, group: string | null, region: string | null,
  groupHidden: Set<string>, base: Lineup, locks: string[]): Promise<Lineup> {
  const keys = new Set(locks.map((k) => k.substring(CHANNEL_LOCK_PREFIX.length)));
  const inside: Channel[] = [];
  for (const key of keys) {
    const c = await db.byKey(key);
    if (!c || c.playlistId !== p.id || c.generation !== p.generation || c.kind !== kind) continue;
    if (group != null && c.groupTitle !== group) continue;
    if (group == null && groupHidden.has(c.groupTitle)) continue;
    if (region != null && c.country !== region && c.language !== region) continue;
    inside.push(c);
  }
  if (!inside.length) return base;
  // Where each locked entry sits in the base lineup (region lists have no position index: there the
  // entries are only filtered out, which may leave a page one entry short).
  const places: number[] = [];
  if (region == null) {
    const groups = group == null && groupHidden.size ? groupsFor(p, kind, null, groupHidden) : null;
    for (const c of inside) {
      let before = await db.countBefore(p, kind, group == null && !groups ? null : c.groupTitle, c.position);
      if (groups) for (const g of groups) { if (g.groupTitle === c.groupTitle) break; before += g.count; }
      places.push(before);
    }
    places.sort((a, b) => a - b);
  }
  return {
    total: Math.max(0, base.total - inside.length),
    async load(o, l) {
      let u = o;
      for (const s of places) { if (s <= u) u++; else break; }
      const got = await base.load(u, l + inside.length);
      return got.filter((c) => !keys.has(c.channelKey)).slice(0, l);
    },
  };
}

async function groupLineup(db: Db, p: Playlist, kind: ContentKindCode, group: string | null, region: string | null, hidden: Set<string>): Promise<Lineup> {
  if (group != null) {
    return region
      ? { total: await db.regionCount(p, kind, group, region), load: (o, l) => db.regionChannels(p, kind, group, region, o, l) }
      : { total: await db.countOf(p, kind, group), load: (o, l) => db.channelsOf(p, kind, group, o, l) };
  }
  const groups = groupsFor(p, kind, region, hidden);
  if (hidden.size === 0) {
    return region
      ? { total: await db.regionCount(p, kind, null, region), load: (o, l) => db.regionChannels(p, kind, null, region, o, l) }
      : { total: await db.countOf(p, kind, null), load: (o, l) => db.channelsOf(p, kind, null, o, l) };
  }
  // A lock is active: read group by group so locked groups never appear.
  return {
    total: groups.reduce((s, g) => s + g.count, 0),
    async load(o, l) {
      const out: Channel[] = [];
      let skip = o;
      for (const g of groups) {
        if (skip >= g.count) { skip -= g.count; continue; }
        out.push(...await (region ? db.regionChannels(p, kind, g.groupTitle, region, skip, l - out.length) : db.channelsOf(p, kind, g.groupTitle, skip, l - out.length)));
        skip = 0;
        if (out.length >= l) break;
      }
      return out;
    },
  };
}
