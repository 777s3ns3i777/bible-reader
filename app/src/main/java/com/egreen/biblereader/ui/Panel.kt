package com.egreen.biblereader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egreen.biblereader.data.VerseRef

/**
 * The selected verse in every chosen version, plus cross-references, the original
 * Hebrew/Greek words and a personal note. Shown as a slide-up sheet on a single screen,
 * or full-time on a second screen (AYN Thor).
 */
@Composable
fun VersePanel(vm: AppViewModel, onSecondScreen: Boolean, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PanelTab.entries.forEach { t -> Pill(t.label, { vm.panelTab = t }, selected = vm.panelTab == t) }
        }
        val n = vm.selected
        if (n == null) {
            Box(Modifier.weight(1f)) {
                MessageBox(
                    if (onSecondScreen) "Tap any verse on the top screen to see it here in every version."
                    else "Tap a verse to compare it.",
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(vm.refLabel(n, withVersion = false), fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = pal.accent)
                    Text(
                        when (vm.panelTab) {
                            PanelTab.COMPARE -> "${vm.compareIds.size} versions · tap one to read in it"
                            PanelTab.XREF -> "Related verses · tap to go there"
                            PanelTab.WORDS -> "The words in the original language"
                            PanelTab.NOTE -> "Your private note for this verse"
                        },
                        fontFamily = Garamond, fontSize = 14.sp, color = pal.muted,
                    )
                }
                if (vm.panelTab == PanelTab.COMPARE) {
                    PlayButton(vm.playing, { if (vm.playing) vm.stopAudio() else vm.readCompareAloud() }, size = 44.dp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f)) {
                when (vm.panelTab) {
                    PanelTab.COMPARE -> CompareList(vm, n)
                    PanelTab.XREF -> CrossRefList(vm, n)
                    PanelTab.WORDS -> WordsList(vm, n)
                    PanelTab.NOTE -> NoteEditor(vm, n)
                }
            }
        }
        if (vm.panelTab == PanelTab.COMPARE) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Choose versions", { vm.panelOpen = false; vm.sub = Sub.VERSIONS }, modifier = Modifier.weight(1f))
            }
        }
        if (onSecondScreen) PlayerControls(vm)
    }
}

@Composable
private fun CompareList(vm: AppViewModel, n: Int) {
    val pal = LocalPal.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(vm.compareIds, key = { it }) { id ->
            val t = vm.translation(id) ?: return@items
            val text = vm.compareTexts[id]
            val isCurrent = id == vm.versionId
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.bg)
                    .border(if (isCurrent) 2.dp else 1.dp, if (isCurrent) pal.accent else pal.line, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { vm.setVersion(id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t.abbr, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = pal.accent)
                    Spacer(Modifier.width(8.dp))
                    Text(t.name, fontFamily = Garamond, fontSize = 14.sp, color = pal.muted, maxLines = 1, modifier = Modifier.weight(1f))
                    if (isCurrent) Text("READING", fontFamily = Cinzel, fontSize = 10.sp, color = pal.accent)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text ?: "Loading…",
                    fontFamily = Garamond, fontSize = (17f * vm.fontScale).sp, lineHeight = (24f * vm.fontScale).sp,
                    color = if (text == null) pal.muted else pal.text,
                )
            }
        }
    }
}

@Composable
private fun CrossRefList(vm: AppViewModel, n: Int) {
    val pal = LocalPal.current
    val refs = vm.xrefs[n]
    when {
        vm.studyLoading && refs == null -> LoadingBox()
        refs.isNullOrEmpty() -> MessageBox(vm.studyError ?: "No cross-references for this verse.")
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(refs) { r ->
                val label = "${vm.bookName(r.book)} ${r.chapter}:${r.verse}" + (r.endVerse?.let { "–$it" } ?: "")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.bg)
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { vm.goTo(VerseRef(r.book, r.chapter, r.verse)) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SvgIcon(crossPath(vm.crossId), pal.gold, size = 16.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(label, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = pal.text, modifier = Modifier.weight(1f))
                    SvgIcon(Ic.NEXT, pal.muted, size = 16.dp)
                }
            }
            item {
                Text(
                    "Cross-references from OpenBible.info (CC BY 4.0)",
                    fontFamily = Garamond, fontSize = 12.sp, color = pal.muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun WordsList(vm: AppViewModel, n: Int) {
    val pal = LocalPal.current
    val words = vm.words[n]
    when {
        vm.studyLoading && words == null -> LoadingBox()
        words.isNullOrEmpty() -> MessageBox(vm.studyError ?: "No original-language words for this verse.")
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(words) { w ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.bg)
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(w.gloss ?: "—", fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = pal.text)
                        Text(
                            listOfNotNull(w.translit, w.strongs).joinToString(" · "),
                            fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 14.sp, color = pal.muted,
                        )
                    }
                    Text(w.text, fontSize = 24.sp, color = pal.accent, textAlign = TextAlign.End)
                }
            }
            item {
                Text(
                    "Berean interlinear (public domain)",
                    fontFamily = Garamond, fontSize = 12.sp, color = pal.muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun NoteEditor(vm: AppViewModel, n: Int) {
    val pal = LocalPal.current
    val ref = VerseRef(vm.bookId, vm.chapterNum, n)
    var text by remember(ref.key) { mutableStateOf(vm.noteFor(ref)) }
    Column {
        Text(vm.verseText(n), fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 16.sp, color = pal.muted, maxLines = 3)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; vm.setNote(it) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
            placeholder = { Text("Write a thought, prayer or question…", fontFamily = Garamond) },
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Garamond, fontSize = 18.sp, color = pal.text),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pal.accent,
                unfocusedBorderColor = pal.line,
                cursorColor = pal.accent,
                focusedContainerColor = pal.bg,
                unfocusedContainerColor = pal.bg,
            ),
        )
        Text("Saved automatically.", fontFamily = Garamond, fontSize = 13.sp, color = pal.muted, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun PlayerControls(vm: AppViewModel) {
    val pal = LocalPal.current
    val voice = vm.currentVoice
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButtonSvg(Ic.BACK, "Previous verse", { vm.moveSelection(-1) })
        PlayButton(vm.playing, { vm.togglePlay() }, size = 50.dp)
        IconButtonSvg(Ic.NEXT, "Next verse", { vm.moveSelection(1) })
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text("Reading in ${vm.current?.abbr ?: ""}", fontFamily = Garamond, fontSize = 15.sp, color = pal.text, maxLines = 1)
            Text(
                if (vm.preparing && vm.playing) "Preparing AI voice…" else if (voice != null) "${voice.name} · ${voice.accent}" else "No AI voice yet",
                fontFamily = Garamond, fontSize = 13.sp, color = pal.muted, maxLines = 1,
            )
        }
        Pill(fmtRate(vm.rate), { vm.cycleRate() })
        Spacer(Modifier.width(6.dp))
        Pill("Voice", { vm.sub = Sub.VOICE })
    }
}
