/** Film and series details from the account they belong to (plot, backdrop, seasons and episodes). */
import type { Ctx } from './app';
import type { Channel } from '../storage/model';
import { makeRef, parseRef, XtreamCredentials } from '../xtream/urls';
import { MovieInfo, SeriesInfo, XtreamClient } from '../xtream/client';
import { itemFromChannel, PlayItem } from '../player/controller';
import { ContentKind, seriesShow } from '../core/m3u';
import { normalize } from '../core/text';

export const client = new XtreamClient(15_000, 60_000);
const cache = new Map<string, Promise<MovieInfo | SeriesInfo | null>>();

export async function account(ctx: Ctx, playlistId: number): Promise<{ server: string; c: XtreamCredentials } | null> {
  const p = (await ctx.db.playlists()).find((x) => x.id === playlistId);
  if (!p?.source || !p.vaultId) return null;
  const c = await ctx.vault.load(p.vaultId);
  return c ? { server: p.source, c } : null;
}

export function isXtreamSeries(url: string): boolean {
  return parseRef(url)?.ref === 'series';
}

export function details(ctx: Ctx, ch: Channel): Promise<MovieInfo | SeriesInfo | null> {
  const ref = parseRef(ch.url);
  if (!ref || (ref.ref !== 'movie' && ref.ref !== 'series')) return Promise.resolve(null);
  const k = ch.url;
  let p = cache.get(k);
  if (!p) {
    p = (async () => {
      const a = await account(ctx, ref.playlistId);
      if (!a) return null;
      try {
        return ref.ref === 'series' ? await client.seriesInfo(a.server, a.c, ref.id) : await client.movieInfo(a.server, a.c, ref.id);
      } catch {
        return null;
      }
    })();
    cache.set(k, p);
    if (cache.size > 200) cache.delete(cache.keys().next().value as string);
  }
  return p;
}

/** Episodes of an account series, ready to play in order. */
export function episodeItems(series: Channel, info: SeriesInfo): PlayItem[] {
  const ref = parseRef(series.url)!;
  return info.episodes.map((e) => ({
    key: `${series.channelKey}:e${e.id}`,
    title: `${series.name} · S${e.season}E${e.episode} ${e.title}`.trim(),
    urls: [makeRef(ref.playlistId, 'episode', e.id, e.extension)],
    isLive: false,
    logo: series.logo,
    poster: e.image ?? series.logo,
    userAgent: null,
    referrer: null,
    drm: false,
    tvgId: null,
    channel: null,
    group: null,
    upNext: [],
  }));
}

const MAX_UP_NEXT = 60;
const EPISODE_KEY = /^(.+):e([^:]+)$/;

/**
 * Episodes that follow an item started without its queue (from "Continue watching"): an account
 * episode is found again through its series (key "<series key>:e<episode id>"), a playlist episode
 * through the next entries of the same show in its category. Empty for anything else (a film).
 */
export async function followingEpisodes(ctx: Ctx, item: PlayItem): Promise<PlayItem[]> {
  const m = EPISODE_KEY.exec(item.key);
  if (m) {
    const series = await ctx.db.byKey(m[1]);
    if (series && isXtreamSeries(series.url)) {
      const info = await details(ctx, series) as SeriesInfo | null;
      if (info && 'episodes' in info) {
        const all = episodeItems(series, info);
        const i = all.findIndex((e) => e.key === item.key);
        if (i >= 0) return all.slice(i + 1, i + 1 + MAX_UP_NEXT);
      }
    }
  }
  const ch = item.channel ?? await ctx.db.byKey(item.key);
  if (!ch || ch.kind !== ContentKind.SERIES || !ch.groupTitle) return [];
  const p = (await ctx.db.playlists()).find((x) => x.id === ch.playlistId);
  if (!p) return [];
  const show = normalize(seriesShow(ch.name));
  const group = await ctx.db.channelsOf(p, ContentKind.SERIES, ch.groupTitle, 0, 20000);
  const i = group.findIndex((c) => c.channelKey === ch.channelKey);
  if (i < 0) return [];
  return group.slice(i + 1).filter((c) => normalize(seriesShow(c.name)) === show).slice(0, MAX_UP_NEXT)
    .map((c) => itemFromChannel(c, ch.groupTitle));
}
