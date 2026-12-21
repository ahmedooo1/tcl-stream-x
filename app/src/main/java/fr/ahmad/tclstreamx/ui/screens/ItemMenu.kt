package fr.ahmad.tclstreamx.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import fr.ahmad.tclstreamx.AppContainer
import fr.ahmad.tclstreamx.R
import fr.ahmad.tclstreamx.data.db.CHANNEL_LOCK_PREFIX
import fr.ahmad.tclstreamx.data.db.ChannelEntity
import fr.ahmad.tclstreamx.data.db.ContentKind
import fr.ahmad.tclstreamx.data.db.LockedGroupEntity
import fr.ahmad.tclstreamx.ui.components.TallyRow
import fr.ahmad.tclstreamx.ui.theme.LocalTallyType
import fr.ahmad.tclstreamx.ui.theme.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A long press (remote: hold OK) opens a short list of choices instead of acting at once:
 * favourite, lock this channel or title, lock its category, forget the "continue watching" point.
 * The menu itself is drawn once by [ItemMenuHost] in the app root.
 */
object ItemMenu {
    /** What was held: a channel, film or series ([key]), or a category ([group]). */
    data class Request(val key: String? = null, val group: String? = null, val resume: Boolean = false)

    var request by mutableStateOf<Request?>(null)
        private set

    /** OK is down on the remote (kept by the app root). */
    var okHeld = false
    private var pending: Request? = null

    fun item(key: String, resume: Boolean = false) = open(Request(key = key, resume = resume))
    fun group(group: String) { if (group.isNotBlank()) open(Request(group = group)) }
    fun close() { request = null }

    /**
     * With the remote, the long press fires while OK is still held: the menu waits for the release,
     * so the held key neither clicks a choice of the menu nor stays pressed on the row behind it.
     */
    private fun open(r: Request) { if (okHeld) pending = r else request = r }

    /** OK released (app root): shows the menu asked for during the press. */
    fun okReleased() {
        okHeld = false
        pending?.let { request = it; pending = null }
    }
}

private class Entry(val label: String, val caution: Boolean = false, val run: () -> Unit)

@Composable
fun ItemMenuHost(c: AppContainer) {
    val req = ItemMenu.request ?: return
    val context = LocalContext.current
    val type = LocalTallyType.current
    val loaded by produceState<Pair<ChannelEntity?, Boolean>?>(null, req) {
        value = withContext(Dispatchers.IO) {
            val ch = req.key?.let { c.db.channels().byKey(it) }
            ch to (req.key != null && c.db.favorites().isFavorite(req.key))
        }
    }
    val (ch, favorite) = loaded ?: return
    val toast = { id: Int -> Toast.makeText(context, id, Toast.LENGTH_SHORT).show() }
    val lock = { lockKey: String, done: Int ->
        c.appScope.launch {
            val message = if (!c.settings.current().pinSet) R.string.parental_need_pin else {
                c.db.locks().lock(LockedGroupEntity(lockKey, 1))
                done
            }
            withContext(Dispatchers.Main) { Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
        }
        Unit
    }
    val group = req.group ?: ch?.groupTitle?.takeIf { it.isNotBlank() }
    val entries = buildList {
        if (ch != null) {
            add(Entry(stringResource(if (favorite) R.string.live_remove_favorite else R.string.live_add_favorite)) {
                c.appScope.launch {
                    if (favorite) c.db.favorites().remove(ch.channelKey)
                    else c.db.favorites().add(fr.ahmad.tclstreamx.data.db.FavoriteEntity(ch.channelKey, System.currentTimeMillis()))
                }
                toast(if (favorite) R.string.live_remove_favorite else R.string.live_add_favorite)
            })
        }
        if (req.resume && req.key != null) {
            add(Entry(stringResource(R.string.menu_forget_resume)) { forgetResume(c, req.key) })
        }
        if (ch != null) {
            val live = ch.kind == ContentKind.LIVE
            add(Entry(stringResource(if (live) R.string.menu_lock_channel else R.string.menu_lock_title), caution = true) {
                lock(CHANNEL_LOCK_PREFIX + ch.channelKey, if (live) R.string.parental_channel_locked else R.string.parental_title_locked)
            })
        }
        if (group != null) {
            add(Entry(stringResource(R.string.menu_lock_group, groupLabel(group)), caution = true) {
                lock(group, R.string.parental_group_locked)
            })
        }
    }
    val title = ch?.name ?: group?.let { groupLabel(it) } ?: ""
    val first = remember(req) { FocusRequester() }
    // The menu opens while OK is still held: the repeats of that press would click the first choice
    // and close the menu at once. OK only counts from a new press made inside the menu.
    val armed = remember(req) { BooleanArray(1) }
    Dialog(onDismissRequest = ItemMenu::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .onPreviewKeyEvent { e ->
                    if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) armed[0] = true
                    !armed[0]
                }
                .width(460.dp)
                .background(Palette.Graphite, RoundedCornerShape(16.dp))
                .border(1.dp, Palette.Hairline, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = type.headline, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 8.dp))
            entries.forEachIndexed { i, e ->
                TallyRow(
                    onClick = { ItemMenu.close(); e.run() },
                    modifier = Modifier.fillMaxWidth().height(50.dp).then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                ) { focused ->
                    Text(
                        e.label,
                        style = type.title.copy(color = if (e.caution && focused) Palette.Tally else Palette.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp),
                    )
                }
            }
            TallyRow(
                onClick = ItemMenu::close,
                modifier = Modifier.fillMaxWidth().height(50.dp).then(if (entries.isEmpty()) Modifier.focusRequester(first) else Modifier),
            ) {
                Text(stringResource(R.string.menu_cancel), style = type.title.copy(color = Palette.Text), modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp))
            }
        }
    }
    LaunchedEffect(req) { runCatching { first.requestFocus() } }
}
