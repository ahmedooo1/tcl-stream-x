package fr.ahmad.tclstreamx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Text
import fr.ahmad.tclstreamx.ui.components.TallyRow
import fr.ahmad.tclstreamx.ui.theme.LocalTallyType
import fr.ahmad.tclstreamx.ui.theme.Palette

/** A row that shows the current choice and opens a short list to change it (a dropdown for the remote). */
@Composable
fun ChoiceRow(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val type = LocalTallyType.current
    TallyRow(onClick = onClick, modifier = modifier.fillMaxWidth().height(50.dp)) { focused ->
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = type.body, modifier = Modifier.weight(1f))
            Text("$value  ▾", style = type.body.copy(color = if (focused) Palette.Tally else Palette.Text))
        }
    }
}

/** The list opened by a [ChoiceRow]: focus starts on the current choice; Back closes it unchanged. */
@Composable
fun ChoiceDialog(title: String, options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val type = LocalTallyType.current
    val current = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .width(420.dp)
                .background(Palette.Graphite, RoundedCornerShape(16.dp))
                .border(1.dp, Palette.Hairline, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = type.headline, modifier = Modifier.padding(bottom = 8.dp))
            options.forEach { (key, name) ->
                val isSelected = key == selected
                TallyRow(
                    onClick = { onPick(key) },
                    selected = isSelected,
                    modifier = Modifier.fillMaxWidth().height(48.dp).then(if (isSelected) Modifier.focusRequester(current) else Modifier),
                ) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = type.title, modifier = Modifier.weight(1f))
                        if (isSelected) Text("●", style = type.mono.copy(color = Palette.Tally))
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { current.requestFocus() } }
}
