package com.egreen.biblereader.ui

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
        PALETTES.chunked(2).forEach { row ->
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
        NavRow("Read aloud voice", vm.currentVoice?.let { "${it.gender} · ${it.accent} accent · ${fmtRate(vm.rate)}" } ?: "Choose a voice") { vm.sub = Sub.VOICE }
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
            "Bible Reader · By E.Green\nFree versions from the Free Use Bible API (bible.helloao.org). Cross-references from OpenBible.info (CC BY 4.0). Original words from the Berean interlinear (public domain). Read-aloud uses your phone's built-in voices.",
            fontFamily = Garamond, fontSize = 15.sp, color = pal.muted,
        )
        Spacer(Modifier.height(20.dp))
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
    val context = LocalContext.current
    var filter by remember { mutableStateOf("All") }
    val shown = vm.voices.filter { filter == "All" || it.gender == filter }
    val grouped = shown.groupBy { it.accent }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        ScreenHeader("Read Aloud") { vm.sub = Sub.NONE }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            listOf("All", "Female", "Male").forEach { f -> Pill(f, { filter = f }, selected = filter == f) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (vm.voices.isEmpty()) {
                item {
                    Text(
                        "No English voices found yet. Tap “Get more voices” below to download some from your phone's speech settings.",
                        fontFamily = Garamond, fontSize = 17.sp, color = pal.text,
                    )
                }
            }
            grouped.forEach { (accent, list) ->
                item(key = "h_$accent") {
                    SectionLabel("$accent accent", Modifier.padding(top = 8.dp))
                }
                items(list, key = { it.name }) { v ->
                    val on = v.name == vm.voiceName
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) pal.surface else pal.bg)
                            .border(1.dp, if (on) pal.accent else pal.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.RadioButton) { vm.chooseVoice(v.name) }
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
                            Text(v.label, fontFamily = Garamond, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = pal.text)
                            Text(v.accent, fontFamily = Garamond, fontSize = 14.sp, color = pal.muted)
                        }
                        IconButtonSvg(Ic.PLAY, "Hear a sample", { vm.previewVoice(v.name) }, tint = pal.accent, filled = true, size = 16.dp)
                    }
                }
            }
            item {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Speed · ${fmtRate(vm.rate)}", fontFamily = Garamond, fontSize = 17.sp, color = pal.text)
                    Slider(
                        value = vm.rate, onValueChange = { vm.updateRate((it * 20).toInt() / 20f) }, valueRange = 0.5f..2f,
                        colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.line),
                    )
                    Text("Pitch · ${"%.2f".format(vm.pitch)}", fontFamily = Garamond, fontSize = 17.sp, color = pal.text)
                    Slider(
                        value = vm.pitch, onValueChange = { vm.updatePitch((it * 20).toInt() / 20f) }, valueRange = 0.5f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.line),
                    )
                    ToggleRow("Highlight and follow the verse being read", vm.followAlong, vm::updateFollowAlong)
                    ToggleRow("Keep going to the next chapter", vm.autoContinue, vm::updateAutoContinue)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sleep timer", fontFamily = Garamond, fontSize = 18.sp, color = pal.text, modifier = Modifier.weight(1f))
                        Pill(if (vm.sleepMinutes == 0) "Off" else "${vm.sleepMinutes} min", { vm.cycleSleep() }, selected = vm.sleepMinutes > 0)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Get more voices", {
                            val i = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(i) }.onFailure {
                                runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }
                        })
                        Pill("Refresh list", { vm.refreshVoices() })
                    }
                    Text(
                        "Voices come free from your phone's text-to-speech engine. Android doesn't label every voice as male or female, so tap ▶ to hear each one.",
                        fontFamily = Garamond, fontSize = 14.sp, color = pal.muted,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
