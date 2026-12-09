package com.egreen.biblereader.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.egreen.biblereader.data.Verse

@Composable
fun ReaderScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    Column(
        Modifier
            .fillMaxSize()
            .padding(8.dp)
            .then(if (vm.pageBorder) Modifier.doubleBorder(pal.line) else Modifier),
    ) {
        ReaderTopBar(vm)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val c = vm.chapter
            when {
                c == null && vm.error != null -> MessageBox(vm.error ?: "", "Try again") { vm.retry() }
                c == null -> LoadingBox()
                else -> VerseList(vm)
            }
            if (vm.selected != null && c != null) {
                SelectionBar(vm, Modifier.align(Alignment.BottomCenter))
            }
        }
        MiniPlayer(vm)
    }
}

@Composable
private fun ReaderTopBar(vm: AppViewModel) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButtonSvg(Ic.BACK, "Previous chapter", { vm.prevChapter() }, tint = pal.muted, size = 18.dp)
        Row(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { vm.sub = Sub.BOOKS }
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${vm.bookName(vm.bookId)} ${vm.chapterNum}",
                fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = pal.text, maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            SvgIcon(Ic.DOWN, pal.muted, size = 14.dp, strokeWidth = 2.2f)
        }
        IconButtonSvg(Ic.NEXT, "Next chapter", { vm.nextChapter() }, tint = pal.muted, size = 18.dp)
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(50))
                .background(pal.surface)
                .border(1.dp, pal.line, RoundedCornerShape(50))
                .clickable(role = Role.Button) { vm.sub = Sub.VERSIONS }
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(vm.current?.abbr ?: "…", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = pal.accent, maxLines = 1)
        }
    }
}

@Composable
private fun VerseList(vm: AppViewModel) {
    val pal = LocalPal.current
    val c = vm.chapter ?: return
    val listState = rememberLazyListState()
    val base = 20f * vm.fontScale

    LaunchedEffect(vm.scrollTarget, c) {
        val t = vm.scrollTarget ?: return@LaunchedEffect
        val idx = c.verses.indexOfFirst { it.number == t }
        vm.scrollTarget = null
        if (idx <= 0) {
            listState.scrollToItem(0)
            return@LaunchedEffect
        }
        val item = idx + 1 // +1 for the chapter title
        val visible = listState.layoutInfo.visibleItemsInfo
        val info = visible.firstOrNull { it.index == item }
        val fullyVisible = info != null && info.offset >= 0 &&
            info.offset + info.size <= listState.layoutInfo.viewportEndOffset - 220
        if (!fullyVisible) listState.animateScrollToItem(item)
    }

    var drag by remember { mutableStateOf(0f) }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(c.bookId, c.chapter) {
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag < -160f) vm.nextChapter() else if (drag > 160f) vm.prevChapter()
                        drag = 0f
                    },
                ) { _, amount -> drag += amount }
            },
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = if (vm.selected != null) 150.dp else 24.dp),
    ) {
        item(key = "title") { ChapterTitle(vm) }
        itemsIndexed(c.verses, key = { i, v -> "${v.number}_$i" }) { i, v ->
            VerseItem(vm, v, first = i == 0, base = base)
        }
        item(key = "footer") {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OrnamentDivider(vm.crossId, show = vm.symbolDividers)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Pill("‹ Previous", { vm.prevChapter() })
                    Pill("Next ›", { vm.nextChapter() }, selected = true)
                }
                Spacer(Modifier.height(10.dp))
                Text("Tip: press and hold any word to see what it means.", fontFamily = Garamond, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontSize = 14.sp, color = pal.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(vm.sourceNote, fontFamily = Garamond, fontSize = 13.sp, color = pal.muted, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ChapterTitle(vm: AppViewModel) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("CHAPTER ${vm.chapterNum}", fontFamily = Cinzel, fontSize = 11.sp, letterSpacing = 3.sp, color = pal.muted)
        Text(
            vm.bookName(vm.bookId).uppercase(),
            fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 4.sp,
            color = pal.accent, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        OrnamentDivider(vm.crossId, show = vm.symbolDividers)
    }
}

@Composable
private fun VerseItem(vm: AppViewModel, v: Verse, first: Boolean, base: Float) {
    val pal = LocalPal.current
    val isSelected = vm.selected == v.number
    val isReading = vm.playing && vm.readingVerse == v.number
    val mark = vm.highlightOf(v.number)
    val bg = when {
        isSelected -> pal.hl
        isReading -> pal.hl.copy(alpha = 0.7f)
        mark != null -> pal.marks.getOrElse(mark) { pal.hl }
        else -> Color.Transparent
    }
    Column {
        if (v.heading != null) {
            Text(
                v.heading,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
                fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = (base * 0.75f).sp,
                color = pal.accent, textAlign = TextAlign.Center,
            )
        } else if (v.paragraph && !first) {
            Spacer(Modifier.height(6.dp))
        }
        val text = buildAnnotatedString {
            withStyle(SpanStyle(fontFamily = Cinzel, fontSize = 0.55.em, baselineShift = BaselineShift.Superscript, color = if (isSelected) pal.accent else pal.muted, fontWeight = FontWeight.Bold)) {
                append("${v.number} ")
            }
            val body = v.text
            val deco = if (isSelected) TextDecoration.Underline else TextDecoration.None
            if (first && vm.dropCaps && body.isNotEmpty() && body[0].isLetter()) {
                withStyle(SpanStyle(fontFamily = Decorative, fontSize = 2.1.em, color = pal.accent)) { append(body[0]) }
                withStyle(SpanStyle(textDecoration = deco)) { append(body.substring(1)) }
            } else {
                withStyle(SpanStyle(textDecoration = deco)) { append(body) }
            }
            // Highlight the word that was pressed while its card is open.
            val r = vm.wordRangeFor(v.number)
            if (r != null && r.last < length) {
                addStyle(SpanStyle(background = vm.wordHighlight), r.first, r.last + 1)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .clickable { vm.tapVerse(v.number) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            val haptics = LocalHapticFeedback.current
            Text(
                text,
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(v.number, text) {
                        detectTapGestures(
                            onTap = { vm.tapVerse(v.number) },
                            onLongPress = { pos ->
                                val l = layout ?: return@detectTapGestures
                                val hit = wordRangeAt(text.text, l.getOffsetForPosition(pos))
                                if (hit != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.openWord(text.text.substring(hit.first, hit.last + 1), v.number, hit)
                                }
                            },
                        )
                    },
                onTextLayout = { layout = it },
                fontFamily = Garamond,
                fontSize = base.sp,
                lineHeight = (base * 1.55f).sp,
                color = pal.text,
            )
            if (vm.isBookmarked(v.number) || vm.hasNote(v.number)) {
                Column(Modifier.padding(start = 4.dp, top = 6.dp)) {
                    if (vm.isBookmarked(v.number)) SvgIcon(Ic.BOOKMARK, pal.accent, size = 14.dp, filled = true)
                    if (vm.hasNote(v.number)) SvgIcon(Ic.NOTE, pal.gold, size = 14.dp)
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(vm: AppViewModel, modifier: Modifier) {
    val pal = LocalPal.current
    val context = LocalContext.current
    var showColors by remember { mutableStateOf(false) }
    val n = vm.selected ?: return
    Column(modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
        if (showColors) {
            Row(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 6.dp)
                    .shadow(8.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(pal.surface)
                    .border(1.dp, pal.line, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pal.marks.forEachIndexed { i, col ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(col.copy(alpha = 0.9f))
                            .border(2.dp, if (vm.highlightOf(n) == i) pal.accent else pal.line, CircleShape)
                            .clickable { vm.setHighlight(i); showColors = false }
                            .semantics { contentDescription = "Highlight colour ${i + 1}" },
                    )
                }
                IconButtonSvg(Ic.CLOSE, "Remove highlight", { vm.setHighlight(null); showColors = false }, tint = pal.muted, size = 18.dp)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
                .background(pal.surface)
                .border(1.dp, pal.line, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarAction(Ic.COMPARE, "Compare", pal.accent) { vm.openPanel(PanelTab.COMPARE) }
            BarAction(Ic.SPEAKER, "Listen") { vm.listenToSelected() }
            BarAction(Ic.PEN, "Mark") { showColors = !showColors }
            BarAction(Ic.BOOKMARK, if (vm.isBookmarked(n)) "Saved" else "Save", filled = vm.isBookmarked(n)) { vm.toggleBookmark() }
            BarAction(Ic.NOTE, "Note") { vm.openPanel(PanelTab.NOTE) }
            BarAction(Ic.SHARE, "Share") {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "“${vm.verseText(n)}”\n— ${vm.refLabel(n)}")
                }
                context.startActivity(Intent.createChooser(send, "Share verse"))
            }
        }
    }
}

@Composable
private fun BarAction(d: String, label: String, tint: Color = LocalPal.current.text, filled: Boolean = false, onClick: () -> Unit) {
    val pal = LocalPal.current
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp)
            .heightIn(min = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SvgIcon(d, if (filled) pal.accent else tint, size = 22.dp, filled = filled)
        Spacer(Modifier.height(3.dp))
        Text(label, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = pal.text, maxLines = 1, softWrap = false)
    }
}

@Composable
fun MiniPlayer(vm: AppViewModel) {
    val pal = LocalPal.current
    val voice = vm.currentVoice
    Row(
        Modifier
            .fillMaxWidth()
            .padding(6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(pal.surface)
            .border(1.dp, pal.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(vm.playing, { vm.togglePlay() })
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val title = if (vm.playing && vm.preparing) {
                "Preparing AI voice…"
            } else if (vm.playing && vm.readingVerse != null) {
                "Reading verse ${vm.readingVerse}"
            } else {
                "Listen to ${vm.bookName(vm.bookId)} ${vm.chapterNum}"
            }
            Text(title, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = pal.text, maxLines = 1)
            Text(
                if (voice != null) "${voice.name} · ${voice.accent} · ${fmtRate(vm.rate)}" else "Tap Voice to get AI voices",
                fontFamily = Garamond, fontSize = 14.sp, color = pal.muted, maxLines = 1,
            )
        }
        Pill("Voice", { vm.sub = Sub.VOICE })
    }
}

fun fmtRate(r: Float): String = (if (r % 1f == 0f) "%.1f" else "%.2f").format(r).trimEnd('0').trimEnd('.').let { "$it×" }

/** The character range of the whole word around a position, or null if it isn't a word. */
fun wordRangeAt(s: String, offset: Int): IntRange? {
    if (s.isEmpty()) return null
    var i = offset.coerceIn(0, s.length - 1)
    fun isW(c: Char) = c.isLetter() || c == '\'' || c == '’'
    if (!isW(s[i]) && i > 0 && isW(s[i - 1])) i -= 1
    if (!isW(s[i])) return null
    var a = i
    var b = i
    while (a > 0 && isW(s[a - 1])) a--
    while (b < s.length - 1 && isW(s[b + 1])) b++
    while (a < b && !s[a].isLetter()) a++
    while (b > a && !s[b].isLetter()) b--
    return if (s[a].isLetter()) a..b else null
}
