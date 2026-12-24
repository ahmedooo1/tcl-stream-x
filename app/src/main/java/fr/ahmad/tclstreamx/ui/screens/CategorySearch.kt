package fr.ahmad.tclstreamx.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fr.ahmad.tclstreamx.R
import fr.ahmad.tclstreamx.ui.components.InputField

/**
 * Search inside the list on screen (a category of channels, films or series), so a title is found
 * without leaving the section for the global search. Filters as the user types. [scope] (the
 * category) clears the field when it changes.
 */
@Composable
fun CategorySearch(scope: Any?, query: String, onQuery: (String) -> Unit, hint: Int = R.string.vod_filter_hint, modifier: Modifier = Modifier) {
    key(scope) {
        InputField(value = query, placeholder = stringResource(hint), onSubmit = onQuery, onChange = onQuery, modifier = modifier)
    }
}

/** Keeps the shows (or channels) whose name contains [query], compared like the database does. */
fun <T> List<T>.matching(query: String, name: (T) -> String): List<T> {
    val q = fr.ahmad.tclstreamx.data.m3u.M3uParser.normalize(query)
    return if (q.isEmpty()) this else filter { fr.ahmad.tclstreamx.data.m3u.M3uParser.normalize(name(it)).contains(q) }
}
