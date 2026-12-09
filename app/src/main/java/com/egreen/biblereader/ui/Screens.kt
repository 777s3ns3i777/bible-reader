package com.egreen.biblereader.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.egreen.biblereader.data.SavedItem
import com.egreen.biblereader.data.Source
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ================================================================ versions

@Composable
fun VersionsScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    var query by remember { mutableStateOf("") }
    val all = vm.translations
    val filtered = all.filter {
        query.isBlank() || it.abbr.contains(query, true) || it.name.contains(query, true)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        ScreenHeader("Bible Versions") { vm.sub = Sub.NONE }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search ${all.size} English versions", fontFamily = Garamond) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.accent, unfocusedBorderColor = pal.line, cursorColor = pal.accent,
                focusedTextColor = pal.text, unfocusedTextColor = pal.text,
            ),
        )
        Text(
            "Tap a version to read in it. Tick the box to include it when you compare a verse.",
            fontFamily = Garamond, fontSize = 15.sp, color = pal.muted, modifier = Modifier.padding(vertical = 8.dp),
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (query.isBlank() && vm.compareIds.isNotEmpty()) {
                item { SectionLabel("Comparing · in this order", Modifier.padding(top = 4.dp)) }
                items(vm.compareIds, key = { "c_$it" }) { id ->
                    val t = vm.translation(id) ?: return@items
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.surface)
                            .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                            .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.abbr, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = pal.accent, modifier = Modifier.width(64.dp))
                        Text(t.name, fontFamily = Garamond, fontSize = 15.sp, color = pal.text, maxLines = 1, modifier = Modifier.weight(1f))
                        IconButtonSvg("M6 15l6-6 6 6", "Move up", { vm.moveCompare(id, true) }, tint = pal.muted, size = 16.dp)
                        IconButtonSvg(Ic.DOWN, "Move down", { vm.moveCompare(id, false) }, tint = pal.muted, size = 16.dp)
                    }
                }
                item { SectionLabel("All versions", Modifier.padding(top = 12.dp)) }
            }
            items(filtered, key = { it.id }) { t ->
                val reading = t.id == vm.versionId
                val comparing = t.id in vm.compareIds
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (reading) pal.surface else pal.bg)
                        .border(if (reading) 2.dp else 1.dp, if (reading) pal.accent else pal.line, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { vm.setVersion(t.id); vm.sub = Sub.NONE }
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t.abbr, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.accent)
                            if (t.source != Source.FREE) {
                                Spacer(Modifier.width(8.dp))
                                Text(if (t.source == Source.ESV) "ESV KEY" else "API.BIBLE", fontFamily = Cinzel, fontSize = 9.sp, color = pal.gold)
                            }
                            if (reading) {
                                Spacer(Modifier.width(8.dp))
                                Text("READING", fontFamily = Cinzel, fontSize = 9.sp, color = pal.accent)
                            }
                        }
                        Text(t.name, fontFamily = Garamond, fontSize = 16.sp, color = pal.text)
                    }
                    Box(
                        Modifier
                            .size(48.dp)
                            .clickable(role = Role.Checkbox) { vm.toggleCompare(t.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (comparing) pal.accent else Color.Transparent)
                                .border(2.dp, if (comparing) pal.accent else pal.line, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (comparing) SvgIcon(Ic.CHECK, pal.onAccent, size = 16.dp, strokeWidth = 2.6f)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// =================================================================== books

@Composable
fun BooksScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    var picked by remember { mutableStateOf<String?>(null) }
    val pb = vm.books.firstOrNull { it.id == picked }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        ScreenHeader(pb?.name ?: "Choose a Book") { if (picked != null) picked = null else vm.sub = Sub.NONE }
        if (pb != null) {
            LazyVerticalGrid(GridCells.Adaptive(60.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items((1..pb.chapters).toList()) { ch ->
                    val on = pb.id == vm.bookId && ch == vm.chapterNum
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) pal.accent else pal.surface)
                            .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) { vm.sub = Sub.NONE; vm.openChapter(pb.id, ch) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("$ch", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (on) pal.onAccent else pal.text)
                    }
                }
            }
        } else {
            val ot = vm.books.filter { it.order <= 39 }
            val nt = vm.books.filter { it.order > 39 }
            LazyVerticalGrid(GridCells.Adaptive(110.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Old Testament" to ot, "New Testament" to nt).forEach { (title, list) ->
                    if (list.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionLabel(title, Modifier.padding(top = 10.dp)) }
                        items(list, key = { it.id }) { b ->
                            val on = b.id == vm.bookId
                            Box(
                                Modifier
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (on) pal.hl else pal.surface)
                                    .border(1.dp, if (on) pal.accent else pal.line, RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) { if (b.chapters == 1) { vm.sub = Sub.NONE; vm.openChapter(b.id, 1) } else picked = b.id }
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(b.name, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = pal.text, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// =================================================================== saved

@Composable
fun SavedScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    var which by remember { mutableStateOf("bookmarks") }
    val list: List<Pair<String, SavedItem>> = when (which) {
        "highlights" -> vm.highlights.toList()
        "notes" -> vm.notes.toList()
        else -> vm.bookmarks.toList()
    }.reversed()
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Saved", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 2.sp, color = pal.accent)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 10.dp)) {
            Pill("Bookmarks · ${vm.bookmarks.size}", { which = "bookmarks" }, selected = which == "bookmarks")
            Pill("Marked · ${vm.highlights.size}", { which = "highlights" }, selected = which == "highlights")
            Pill("Notes · ${vm.notes.size}", { which = "notes" }, selected = which == "notes")
        }
        if (list.isEmpty()) {
            MessageBox("Nothing here yet. Tap a verse while reading, then Save, Mark or Note.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.first }) { (key, item) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (which == "highlights") pal.marks.getOrElse(item.extra.toIntOrNull() ?: 0) { pal.surface } else pal.surface,
                            )
                            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { vm.goTo(item.ref) }
                            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.label, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = pal.accent)
                            Text(item.text, fontFamily = Garamond, fontSize = 17.sp, color = pal.text, maxLines = 3)
                            if (which == "notes") {
                                Spacer(Modifier.height(4.dp))
                                Text("✎ ${item.extra}", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
                            }
                        }
                        IconButtonSvg(Ic.CLOSE, "Remove", { vm.removeSaved(which, key) }, tint = pal.muted, size = 16.dp)
                    }
                }
            }
        }
    }
}

// =================================================================== daily

@Composable
fun DailyScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    val context = LocalContext.current
    val ref = vm.dailyRef
    LaunchedEffect(vm.versionId, vm.books) { vm.loadDaily() }
    val label = "${vm.bookName(ref.bookId)} ${ref.chapter}:${ref.verse}"
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surface)
                .then(if (vm.pageBorder) Modifier.doubleBorder(pal.line) else Modifier)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("VERSE OF THE DAY", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 3.sp, color = pal.muted)
            Text(SimpleDateFormat("EEEE, MMMM d", Locale.US).format(Date()), fontFamily = Garamond, fontSize = 15.sp, color = pal.muted)
            Spacer(Modifier.height(10.dp))
            OrnamentDivider(vm.crossId, show = vm.symbolDividers)
            Spacer(Modifier.height(14.dp))
            val text = vm.dailyText
            if (text == null) {
                Text("Loading…", fontFamily = Garamond, fontSize = 18.sp, color = pal.muted)
            } else {
                Text(
                    buildAnnotatedString {
                        if (vm.dropCaps && text.isNotEmpty() && text[0].isLetter()) {
                            withStyle(SpanStyle(fontFamily = Decorative, fontSize = 1.9.em, color = pal.accent)) { append(text[0]) }
                            append(text.substring(1))
                        } else append(text)
                    },
                    fontFamily = Garamond, fontSize = (23f * vm.fontScale).sp, lineHeight = (33f * vm.fontScale).sp,
                    color = pal.text, textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("$label · ${vm.current?.abbr ?: ""}", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp, color = pal.accent)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Listen", { vm.dailyText?.let { vm.speakText("$label. $it") } }, selected = true)
            Pill("Open chapter", { vm.goTo(ref) })
            Pill("Share", {
                val t = vm.dailyText ?: return@Pill
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "“$t”\n— $label (${vm.current?.abbr ?: ""})")
                }
                context.startActivity(Intent.createChooser(send, "Share verse"))
            })
        }
        NavRow("Continue reading", "${vm.bookName(vm.bookId)} ${vm.chapterNum} · ${vm.current?.abbr ?: ""}") { vm.tab = Tab.READ }
    }
}
