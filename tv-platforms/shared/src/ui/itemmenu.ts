/**
 * The long-press menu (hold OK), as on Android: favourite, lock this channel or title, lock its
 * category, forget the "continue watching" point. Only the choices that fit what was held appear.
 */
import type { Ctx } from './app';
import { groupLabel } from './labels';
import { t } from '../i18n/index';
import { S } from '../storage/db';
import { CHANNEL_LOCK_PREFIX, type LockedGroup } from '../storage/model';
import { ContentKind } from '../core/m3u';
import { Pin } from '../security/pin';

export interface MenuTarget {
  /** Channel, film or series key. */
  key?: string;
  /** Category name; taken from the channel when only a key is given. */
  group?: string;
  /** Held on a "continue watching" card. */
  resume?: boolean;
  /** Title when the key is not a channel (an episode in "continue watching"). */
  title?: string;
}

/** Shows the menu and applies the choice; resolves true when something changed (lists to redraw). */
export async function itemMenu(ctx: Ctx, target: MenuTarget): Promise<boolean> {
  const ch = target.key ? await ctx.db.byKey(target.key) : undefined;
  const fav = ch ? await ctx.db.isFavorite(ch.channelKey) : false;
  const group = target.group ?? (ch?.groupTitle || undefined);
  const live = ch?.kind === ContentKind.LIVE;
  const buttons: [string, string][] = [];
  if (ch) buttons.push(['fav', t(fav ? 'live_remove_favorite' : 'live_add_favorite')]);
  if (target.resume && target.key) buttons.push(['forget', t('menu_forget_resume')]);
  if (ch) buttons.push(['lockitem', t(live ? 'menu_lock_channel' : 'menu_lock_title')]);
  if (group) buttons.push(['lockgroup', t('menu_lock_group', groupLabel(group))]);
  buttons.push(['cancel', t('menu_cancel')]);
  const title = ch?.name ?? target.title ?? (group ? groupLabel(group) : '');
  const r = await ctx.dialog({ title, buttons, vertical: true });
  switch (r) {
    case 'fav':
      if (!ch) return false;
      await ctx.db.toggleFavorite(ch.channelKey);
      ctx.toast(t(fav ? 'live_remove_favorite' : 'live_add_favorite'));
      return true;
    case 'forget':
      await ctx.db.delete(S.progress, target.key!);
      return true;
    case 'lockitem':
      if (!ch) return false;
      return lock(ctx, CHANNEL_LOCK_PREFIX + ch.channelKey, live ? 'parental_channel_locked' : 'parental_title_locked');
    case 'lockgroup':
      return group ? lock(ctx, group, 'parental_group_locked') : false;
    default:
      return false;
  }
}

async function lock(ctx: Ctx, groupTitle: string, done: Parameters<typeof t>[0]): Promise<boolean> {
  if (!await new Pin(ctx.db).isSet()) { ctx.toast(t('parental_need_pin')); return false; }
  await ctx.db.put<LockedGroup>(S.locks, { groupTitle, hidden: 1 });
  ctx.toast(t(done));
  return true;
}
