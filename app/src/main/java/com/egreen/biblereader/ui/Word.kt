package com.egreen.biblereader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egreen.biblereader.data.OriginalWord

/**
 * The card shown when a word is pressed and held: its meaning, the original Hebrew/Greek
 * word behind it, and ▶ buttons to hear either one with the AI voice.
 */
@Composable
fun WordCard(vm: AppViewModel, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val word = vm.lookupWord
    if (word == null) {
        MessageBox("Press and hold any word in the reader to see what it means and the original Hebrew or Greek word.")
        return
    }
    var showAll by remember(word, vm.lookupVerse) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---- English word
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(word, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, color = pal.text)
                val ph = vm.lookupDict?.phonetic
                Text(
                    listOfNotNull(ph, "${vm.bookName(vm.bookId)} ${vm.chapterNum}:${vm.lookupVerse}").joinToString("  ·  "),
                    fontFamily = Garamond, fontSize = 15.sp, color = pal.muted,
                )
            }
            PlayButton(false, { vm.speakWord(word) }, size = 46.dp)
        }

        vm.lookupGlossary?.let { g ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.hl)
                    .padding(12.dp),
            ) {
                SectionLabel("In the King James Bible")
                Text(g, fontFamily = Garamond, fontSize = 18.sp, color = pal.text)
            }
        }

        SectionLabel("Meaning")
        when {
            vm.lookupDictLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = pal.accent, strokeWidth = 2.dp, modifier = Modifier.padding(end = 10.dp))
                Text("Looking it up…", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
            }
            vm.lookupDict?.definitions.isNullOrEmpty() -> Text(
                if (vm.lookupDictFailed) "Couldn't reach the dictionary. Check your internet connection." else "No dictionary entry for this word.",
                fontFamily = Garamond, fontSize = 16.sp, color = pal.muted,
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.lookupDict?.definitions.orEmpty().forEach { d ->
                    Text(
                        androidx.compose.ui.text.buildAnnotatedString {
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic, color = pal.accent))
                            append(d.partOfSpeech)
                            pop()
                            append("  ")
                            append(d.text)
                        },
                        fontFamily = Garamond, fontSize = 17.sp, color = pal.text,
                    )
                }
            }
        }

        // ---- Original language
        SectionLabel("Original word")
        val matches = vm.lookupMatches
        when {
            matches == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = pal.accent, strokeWidth = 2.dp, modifier = Modifier.padding(end = 10.dp))
                Text("Finding the Hebrew or Greek…", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
            }
            matches.isEmpty() -> {
                Text(
                    if (vm.lookupAll.isEmpty()) "The original words for this verse aren't available right now."
                    else "This English word doesn't line up with one original word here. These are all the original words in the verse:",
                    fontFamily = Garamond, fontSize = 16.sp, color = pal.muted,
                )
                LaunchedEffect(vm.lookupAll) { vm.lookupAll.forEach { vm.loadLexicon(it) } }
                vm.lookupAll.forEach { OriginalRow(vm, it, detailed = false) }
            }
            else -> {
                matches.forEach { OriginalRow(vm, it, detailed = true) }
                if (vm.lookupAll.size > matches.size) {
                    Pill(if (showAll) "Hide other words" else "All words in this verse", { showAll = !showAll })
                    if (showAll) {
                        LaunchedEffect(Unit) { vm.lookupAll.forEach { vm.loadLexicon(it) } }
                        vm.lookupAll.filter { it !in matches }.forEach { OriginalRow(vm, it, detailed = false) }
                    }
                }
            }
        }

        Text(
            "Meanings: Wiktionary (CC BY-SA). Lexicon: STEPBible.org, Tyndale House (CC BY 4.0). Original words: Berean interlinear. Hebrew and Greek pronunciation is spoken from the transliteration, so it's an approximation.",
            fontFamily = Garamond, fontSize = 12.sp, color = pal.muted,
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun OriginalRow(vm: AppViewModel, w: OriginalWord, detailed: Boolean) {
    val pal = LocalPal.current
    val lex = vm.lexFor(w)
    var expanded by remember(w) { mutableStateOf(false) }
    val lang = when (w.language.lowercase()) {
        "hebrew" -> "Hebrew"
        "aramaic" -> "Aramaic"
        "greek" -> "Greek"
        else -> w.language.replaceFirstChar { it.uppercase() }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(pal.bg)
            .border(1.dp, if (detailed) pal.accent else pal.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { expanded = !expanded }
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    w.text,
                    fontSize = if (detailed) 34.sp else 26.sp,
                    color = pal.accent,
                )
                val translit = lex?.transliteration ?: w.translit
                Text(
                    listOfNotNull(translit, lang, w.strongs).joinToString(" · "),
                    fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 15.sp, color = pal.muted,
                )
            }
            IconButtonSvg(Ic.PLAY, "Say ${w.text}", { vm.speakOriginal(w) }, tint = pal.accent, filled = true, size = 18.dp)
        }
        val gloss = lex?.gloss ?: w.gloss
        if (gloss != null) {
            Text(gloss, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = pal.text)
        }
        if (lex != null && lex.definition.isNotBlank() && (detailed || expanded)) {
            Spacer(Modifier.width(4.dp))
            Text(
                lex.definition.replace(Regex("\n{2,}"), "\n"),
                fontFamily = Garamond, fontSize = 16.sp, color = pal.text,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                textAlign = TextAlign.Start,
            )
            if (!expanded) Text("Tap for more", fontFamily = Garamond, fontSize = 13.sp, color = pal.accent)
        }
    }
}
