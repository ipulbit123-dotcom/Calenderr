package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.DateField
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DATE_PATTERNS = listOf("d/M/yyyy", "d-M-yyyy", "yyyy-M-d", "d.M.yyyy").map { DateTimeFormatter.ofPattern(it) }

private fun parseDate(q: String): LocalDate? = DATE_PATTERNS.firstNotNullOfOrNull { f ->
    runCatching { LocalDate.parse(q.trim(), f) }.getOrNull()
}

@Composable
fun SearchScreen(vm: AppViewModel, onBack: () -> Unit, onDayClick: (LocalDate) -> Unit) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val results = remember(query, engine) { vm.search(query) }
    val dateHit = parseDate(query)

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    ScreenScaffold(title = "Cari", onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding().imePadding()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                placeholder = { Text("Cari libur, SPL, catatan, cuti… atau 17/8/2027") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            )
            DateField(
                "Atau lompat ke tanggal",
                null,
                onPick = { vm.select(it); onDayClick(it) },
                modifier = Modifier.padding(16.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (dateHit != null) {
                    item {
                        ListItem(
                            headlineContent = { Text("Buka ${dateHit.fullDate()}") },
                            leadingContent = { Icon(Icons.Outlined.Event, null) },
                            modifier = Modifier.clickable { vm.select(dateHit); onDayClick(dateHit) },
                        )
                    }
                }
                if (query.trim().length >= 2 && results.isEmpty() && dateHit == null) {
                    item { Column(Modifier.padding(16.dp)) { EmptyText("Tidak ditemukan hasil untuk \"$query\".") } }
                }
                items(results) { r ->
                    ListItem(
                        headlineContent = { Text(r.title, maxLines = 2) },
                        supportingContent = { Text(r.subtitle, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.clickable { vm.select(r.date); onDayClick(r.date) },
                    )
                }
            }
        }
    }
}
