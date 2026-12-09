package com.egreen.biblereader.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.egreen.biblereader.voice.PACKS
import com.egreen.biblereader.voice.VOICES
import com.egreen.biblereader.voice.VoicePack

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 2.sp, color = pal.accent)

        // Live preview
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(pal.surface)
                .then(if (vm.pageBorder) Modifier.doubleBorder(pal.line, 14.dp) else Modifier.border(1.dp, pal.line, RoundedCornerShape(14.dp)))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (vm.symbolDividers) SvgIcon(crossPath(vm.crossId), pal.gold, size = 30.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                buildAnnotatedString {
                    if (vm.dropCaps) {
                        withStyle(SpanStyle(fontFamily = Decorative, fontSize = 1.7.em, color = pal.accent)) { append("T") }
                    } else append("T")
                    append("he LORD is my shepherd; I shall not want.")
                },
                fontFamily = Garamond, fontSize = (19f * vm.fontScale).sp, color = pal.text, textAlign = TextAlign.Center,
            )
            Text("PSALM 23:1 · KJV", fontFamily = Cinzel, fontSize = 11.sp, letterSpacing = 2.sp, color = pal.muted)
        }

        SectionLabel("Theme")
        val customPreview = customPalette(vm.customBase, vm.customAccent, vm.customGold)
        (PALETTES + OLED + customPreview).chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p ->
                    val on = p.id == vm.themeId
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.bg)
                            .border(if (on) 3.dp else 1.dp, if (on) pal.accent else pal.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { vm.setTheme(p.id) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(p.accent, p.gold, p.text).forEach { c ->
                                Box(Modifier.size(16.dp).clip(CircleShape).background(c))
                            }
                        }
                        Text(p.name, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = p.text)
                    }
                }
            }
        }

        if (vm.themeId == "custom") CustomThemeEditor(vm)

        SectionLabel("Word highlight colour")
        Text("Used to mark a word when you press and hold it.", fontFamily = Garamond, fontSize = 15.sp, color = pal.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WORD_HIGHLIGHTS.forEach { c ->
                val on = c == vm.wordHighlightColor
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color(c))
                        .border(if (on) 3.dp else 1.dp, if (on) pal.text else pal.line, CircleShape)
                        .clickable(role = Role.RadioButton) { vm.updateWordHighlightColor(c) },
                )
            }
        }
        Text(
            buildAnnotatedString {
                append("For God so ")
                withStyle(SpanStyle(background = vm.wordHighlight)) { append("loved") }
                append(" the world")
            },
            fontFamily = Garamond, fontSize = 19.sp, color = pal.text,
        )

        SectionLabel("Cross & symbol")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CROSSES.forEach { (id, label, path) ->
                val on = id == vm.crossId
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) pal.accent else pal.surface)
                        .border(1.dp, pal.line, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { vm.setCross(id) }
                        .padding(vertical = 8.dp)
                        .semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SvgIcon(path, if (on) pal.onAccent else pal.text, size = 22.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(label, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 9.sp, color = if (on) pal.onAccent else pal.text, maxLines = 1)
                }
            }
        }

        SectionLabel("Ornaments")
        Column {
            ToggleRow("Illuminated first letters", vm.dropCaps, vm::updateDropCaps)
            ToggleRow("Double-line page border", vm.pageBorder, vm::updatePageBorder)
            ToggleRow("Symbol between chapters", vm.symbolDividers, vm::updateSymbolDividers)
        }

        SectionLabel("Text size")
        Slider(
            value = vm.fontScale, onValueChange = vm::updateFontScale, valueRange = 0.8f..1.6f,
            colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.line),
        )

        SectionLabel("Reading")
        NavRow("AI read-aloud voice", vm.currentVoice?.let { "${it.name} · ${it.gender} · ${it.accent} · ${fmtRate(vm.rate)}" } ?: "Download AI voices") { vm.sub = Sub.VOICE }
        NavRow("Bible versions", "Reading ${vm.current?.abbr ?: "…"} · comparing ${vm.compareIds.size} · ${vm.translations.size} available") { vm.sub = Sub.VERSIONS }

        SectionLabel("Second screen")
        ToggleRow(
            "Use the second screen",
            vm.secondScreenAuto,
            vm::updateSecondScreenAuto,
            sub = if (vm.secondScreenActive) "Second screen in use — verse details show there"
            else "On dual-screen devices like the AYN Thor, verse details move to the bottom screen",
        )

        SectionLabel("More versions (optional)")
        KeysEditor(vm)

        SectionLabel("About")
        Text(
            "Bible Reader · By E.Green\nFree versions from the Free Use Bible API (bible.helloao.org). Cross-references from OpenBible.info (CC BY 4.0). Original words from the Berean interlinear (public domain). Read-aloud uses Kokoro and Piper AI voices on your device.",
            fontFamily = Garamond, fontSize = 15.sp, color = pal.muted,
        )
        Spacer(Modifier.height(10.dp))
        OrnamentDivider(vm.crossId)
        Text(
            "App Made By E.Green",
            modifier = Modifier.fillMaxWidth(),
            fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 2.sp,
            color = pal.accent, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun KeysEditor(vm: AppViewModel) {
    val pal = LocalPal.current
    var api by remember { mutableStateOf(vm.apiBibleKey) }
    var esv by remember { mutableStateOf(vm.esvKey) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = pal.accent, unfocusedBorderColor = pal.line, cursorColor = pal.accent,
        focusedTextColor = pal.text, unfocusedTextColor = pal.text,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Add a free personal key to unlock up to 3 modern versions (like NIV, NKJV, NLT) from API.Bible, and the ESV from Crossway. Sign up at api.bible and api.esv.org.",
            fontFamily = Garamond, fontSize = 15.sp, color = pal.muted,
        )
        OutlinedTextField(
            value = api, onValueChange = { api = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("API.Bible key") }, colors = colors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = esv, onValueChange = { esv = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("ESV API key") }, colors = colors,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Pill("Save keys", { vm.saveKeys(api, esv) }, selected = true)
    }
}

// ================================================================== voice

@Composable
fun VoiceScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    var filter by remember { mutableStateOf("All") }
    val shown = vm.voices.filter { filter == "All" || it.gender == filter }
    val grouped = shown.groupBy { it.accent }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        ScreenHeader("AI Voices") { vm.sub = Sub.NONE }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.audioMessage?.let { msg ->
                item(key = "msg") {
                    Text(
                        msg,
                        fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = pal.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.hl)
                            .padding(12.dp),
                    )
                }
            }
            item(key = "packs_h") {
                Column {
                    SectionLabel("Voice packs")
                    Text(
                        "Natural AI voices that run on your phone — free, unlimited and offline once downloaded. Use Wi-Fi for the download.",
                        fontFamily = Garamond, fontSize = 15.sp, color = pal.muted,
                    )
                }
            }
            items(PACKS, key = { "p_" + it.id }) { p -> PackRow(vm, p) }

            if (vm.voices.isNotEmpty()) {
                item(key = "filter") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                        listOf("All", "Female", "Male").forEach { f -> Pill(f, { filter = f }, selected = filter == f) }
                    }
                }
            }
            grouped.forEach { (accent, list) ->
                item(key = "h_$accent") {
                    SectionLabel("$accent accent", Modifier.padding(top = 8.dp))
                }
                items(list, key = { it.id }) { v ->
                    val on = v.id == vm.currentVoice?.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) pal.surface else pal.bg)
                            .border(1.dp, if (on) pal.accent else pal.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { vm.chooseVoice(v.id) }
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).border(2.dp, if (on) pal.accent else pal.line, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) Box(Modifier.size(11.dp).clip(CircleShape).background(pal.accent))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.name, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = pal.text)
                            Text("${v.gender} · ${v.accent}", fontFamily = Garamond, fontSize = 14.sp, color = pal.muted)
                        }
                        IconButtonSvg(Ic.PLAY, "Hear ${v.name}", { vm.previewVoice(v.id) }, tint = pal.accent, filled = true, size = 16.dp)
                    }
                }
            }
            item(key = "controls") {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Speed · ${fmtRate(vm.rate)}", fontFamily = Garamond, fontSize = 17.sp, color = pal.text)
                    Slider(
                        value = vm.rate, onValueChange = { vm.updateRate((it * 20).toInt() / 20f) }, valueRange = 0.5f..1.75f,
                        colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.line),
                    )
                    Text("Pitch · ${"%.2f".format(vm.pitch)}", fontFamily = Garamond, fontSize = 17.sp, color = pal.text)
                    Slider(
                        value = vm.pitch, onValueChange = { vm.updatePitch((it * 20).toInt() / 20f) }, valueRange = 0.8f..1.2f,
                        colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.line),
                    )
                    ToggleRow("Highlight and follow the verse being read", vm.followAlong, vm::updateFollowAlong)
                    ToggleRow("Keep going to the next chapter", vm.autoContinue, vm::updateAutoContinue)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sleep timer", fontFamily = Garamond, fontSize = 18.sp, color = pal.text, modifier = Modifier.weight(1f))
                        Pill(if (vm.sleepMinutes == 0) "Off" else "${vm.sleepMinutes} min", { vm.cycleSleep() }, selected = vm.sleepMinutes > 0)
                    }
                    Text(
                        "Voices: Kokoro and Piper open-source AI voices, generated on this device.",
                        fontFamily = Garamond, fontSize = 13.sp, color = pal.muted,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PackRow(vm: AppViewModel, p: VoicePack) {
    val pal = LocalPal.current
    val state = vm.packState[p.id]
    val error = vm.packError[p.id]
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(pal.surface)
            .border(1.dp, if (state == 2f) pal.accent else pal.line, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.title, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.text)
                Text("${p.detail} · ${p.sizeMb} MB", fontFamily = Garamond, fontSize = 15.sp, color = pal.muted)
            }
            val sampleId = VOICES.firstOrNull { it.packId == p.id }?.id
            if (sampleId != null && state != 2f) {
                IconButtonSvg(Ic.PLAY, "Hear a sample", { vm.previewVoice(sampleId) }, tint = pal.accent, filled = true, size = 16.dp)
            }
            when {
                state == null -> Pill("Download", { vm.installPack(p) }, selected = true)
                state == 2f -> Pill("Remove", { vm.deletePack(p) })
                else -> {}
            }
        }
        if (state != null && state != 2f) {
            Spacer(Modifier.height(8.dp))
            if (state < 0f) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = pal.accent, trackColor = pal.line)
                Text("Unpacking voices… (about a minute)", fontFamily = Garamond, fontSize = 14.sp, color = pal.muted)
            } else {
                LinearProgressIndicator(progress = { state }, modifier = Modifier.fillMaxWidth(), color = pal.accent, trackColor = pal.line)
                Text("Downloading… ${(state * 100).toInt()}%", fontFamily = Garamond, fontSize = 14.sp, color = pal.muted)
            }
        }
        if (state == 2f) {
            Text("Installed", fontFamily = Garamond, fontSize = 14.sp, color = pal.accent)
        }
        if (error != null) {
            Text(error, fontFamily = Garamond, fontSize = 14.sp, color = pal.accent)
        }
    }
}

@Composable
private fun CustomThemeEditor(vm: AppViewModel) {
    val pal = LocalPal.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(pal.surface)
            .border(1.dp, pal.line, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Build your theme", fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.text)
        Text("Background", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("oled" to "OLED black", "dark" to "Dark", "light" to "Light").forEach { (id, label) ->
                Pill(label, { vm.updateCustomBase(id) }, selected = vm.customBase == id)
            }
        }
        Text("Accent colour (titles, buttons)", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
        Swatches(vm.customAccent) { vm.updateCustomAccent(it) }
        Text("Ornament colour (crosses, borders)", fontFamily = Garamond, fontSize = 16.sp, color = pal.muted)
        Swatches(vm.customGold) { vm.updateCustomGold(it) }
    }
}

@Composable
private fun Swatches(selected: Int, onPick: (Int) -> Unit) {
    val pal = LocalPal.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ACCENT_CHOICES.forEach { c ->
            val on = c == selected
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Color(c))
                    .border(if (on) 3.dp else 1.dp, if (on) pal.text else pal.line, CircleShape)
                    .clickable(role = Role.RadioButton) { onPick(c) },
            )
        }
    }
}
