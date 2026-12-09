package com.egreen.biblereader.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibleApp(vm: AppViewModel) {
    val pal = vm.pal
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = !pal.dark
        c.isAppearanceLightNavigationBars = !pal.dark
        window.decorView.setBackgroundColor(android.graphics.Color.argb(255, (pal.bg.red * 255).toInt(), (pal.bg.green * 255).toInt(), (pal.bg.blue * 255).toInt()))
    }
    BibleTheme(pal) {
        Box(Modifier.fillMaxSize().background(pal.bg).safeDrawingPadding()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (vm.sub) {
                        Sub.VOICE -> VoiceScreen(vm)
                        Sub.VERSIONS -> VersionsScreen(vm)
                        Sub.BOOKS -> BooksScreen(vm)
                        Sub.NONE -> when (vm.tab) {
                            Tab.READ -> ReaderScreen(vm)
                            Tab.DAILY -> DailyScreen(vm)
                            Tab.SAVED -> SavedScreen(vm)
                            Tab.SETTINGS -> SettingsScreen(vm)
                        }
                    }
                }
                if (vm.sub == Sub.NONE) BottomNav(vm)
            }
        }

        if (vm.panelOpen && !vm.useSecondScreen) {
            val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            ModalBottomSheet(
                onDismissRequest = { vm.panelOpen = false },
                sheetState = sheet,
                containerColor = pal.surface,
                contentColor = pal.text,
            ) {
                VersePanel(vm, onSecondScreen = false, modifier = Modifier.fillMaxHeight(0.88f))
            }
        }

        if (vm.wordOpen && !vm.useSecondScreen) {
            val wordSheet = rememberModalBottomSheetState(skipPartiallyExpanded = false)
            ModalBottomSheet(
                onDismissRequest = { vm.wordOpen = false; if (vm.playing) vm.stopAudio() },
                sheetState = wordSheet,
                containerColor = pal.surface,
                contentColor = pal.text,
            ) {
                WordCard(vm, modifier = Modifier.fillMaxHeight(0.85f).padding(horizontal = 12.dp))
            }
        }

        BackHandler(enabled = vm.sub != Sub.NONE || vm.tab != Tab.READ || vm.selected != null) {
            when {
                vm.sub != Sub.NONE -> vm.sub = Sub.NONE
                vm.tab != Tab.READ -> vm.tab = Tab.READ
                else -> vm.clearSelection()
            }
        }
    }
}

@Composable
private fun BottomNav(vm: AppViewModel) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(pal.bg)
            .border(width = 1.dp, color = pal.line)
            .padding(vertical = 4.dp),
    ) {
        NavItem(Ic.BOOK, "Read", vm.tab == Tab.READ) { vm.tab = Tab.READ }
        NavItem(Ic.SUN, "Daily", vm.tab == Tab.DAILY) { vm.tab = Tab.DAILY }
        NavItem(Ic.BOOKMARK, "Saved", vm.tab == Tab.SAVED) { vm.tab = Tab.SAVED }
        NavItem(crossPath(vm.crossId), "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(d: String, label: String, on: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    val c = if (on) pal.accent else pal.muted
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = 52.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SvgIcon(d, c, size = 22.dp)
        Spacer(Modifier.height(2.dp))
        Text(label, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = c)
    }
}

/** What the bottom screen of a dual-screen device shows. */
@Composable
fun SecondScreen(vm: AppViewModel) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().background(pal.surface)) {
        VersePanel(vm, onSecondScreen = true)
    }
}
