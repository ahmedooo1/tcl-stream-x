package fr.ahmad.tclstreamx.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch

/** Far enough to reach either end from the last focusable item (the list clamps the rest). */
private const val TO_THE_END = 20_000f

/**
 * Remote control in a vertical list (page, side panel, grid). When no focusable item is left in the
 * direction pressed, focus used to leave the list, usually to the side rail, while the titles and notes
 * above or below stayed hidden. Now:
 * - Down never leaves the list; at the last item it scrolls to show the end of the page.
 * - Up first scrolls to the top of the page. Then it stays (pages and panels) or, with [leaveUpward],
 *   goes on to the controls placed above the list (filters, sort chips, guide buttons).
 * Left and right are unchanged, so the side rail is still one press to the left.
 * Put it before any restoreListFocus() of the same list.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.remoteListFocus(state: ScrollableState, leaveUpward: Boolean = false): Modifier {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    return this
        // Nothing focusable at all further down (the end of Settings: the About card and notes) or up:
        // the focus search finds no candidate, so the exit rule below never runs. Move the focus here,
        // and when it cannot move, scroll the page instead.
        .onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
            val direction = when (e.key) {
                Key.DirectionDown -> FocusDirection.Down
                Key.DirectionUp -> FocusDirection.Up
                else -> return@onKeyEvent false
            }
            if (!focusManager.moveFocus(direction)) {
                if (direction == FocusDirection.Down && state.canScrollForward) scope.launch { state.animateScrollBy(TO_THE_END) }
                if (direction == FocusDirection.Up && state.canScrollBackward) scope.launch { state.animateScrollBy(-TO_THE_END) }
            }
            true
        }
        .focusProperties {
            exit = { direction ->
                when (direction) {
                    FocusDirection.Up -> when {
                        state.canScrollBackward -> {
                            scope.launch { state.animateScrollBy(-TO_THE_END) }
                            FocusRequester.Cancel
                        }
                        leaveUpward -> FocusRequester.Default
                        else -> FocusRequester.Cancel
                    }
                    FocusDirection.Down -> {
                        if (state.canScrollForward) scope.launch { state.animateScrollBy(TO_THE_END) }
                        FocusRequester.Cancel
                    }
                    else -> FocusRequester.Default
                }
            }
        }
        .focusGroup()
}

/**
 * Same job as Compose's focusRestorer(): when focus comes back to the list, it lands on the item that
 * had it last, or on the default item when that one is gone. Compose 1.7's focusRestorer also pins the
 * last focused item, and when that item leaves the list (a category locked with a long press, a
 * favourite removed, a playlist deleted) the pin is released twice when focus re-enters:
 * "IllegalStateException: Release should only be called once", and the app crashes. Newer Compose
 * removed that pin; this does the same without upgrading.
 *
 * The focused item is noted on every key press inside the list, so it does not depend on an exit
 * rule (several lists already set their own). Use it where focusRestorer() was, right before the list.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Modifier.restoreListFocus(): Modifier {
    val requester = remember { FocusRequester() }
    return this
        .onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown) requester.saveFocusedChild()
            false
        }
        .focusRequester(requester)
        .focusProperties {
            enter = { if (requester.restoreFocusedChild()) FocusRequester.Cancel else FocusRequester.Default }
        }
}
