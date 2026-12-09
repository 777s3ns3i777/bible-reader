package com.egreen.biblereader.ui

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Two thin lines, like the double rule around an old manuscript page. */
fun Modifier.doubleBorder(color: Color, radius: Dp = 16.dp): Modifier = this
    .border(1.dp, color, RoundedCornerShape(radius))
    .padding(3.dp)
    .border(1.dp, color, RoundedCornerShape(radius - 3.dp))

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Text(
        text.uppercase(),
        modifier = modifier,
        fontFamily = Cinzel,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 2.sp,
        color = pal.muted,
    )
}

@Composable
fun IconButtonSvg(
    d: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalPal.current.text,
    filled: Boolean = false,
    size: Dp = 22.dp,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        SvgIcon(d, tint, size = size, filled = filled)
    }
}

@Composable
fun PlayButton(playing: Boolean, onClick: () -> Unit, size: Dp = 46.dp) {
    val pal = LocalPal.current
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(pal.accent)
            .border(2.dp, pal.gold, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (playing) "Pause" else "Play" },
        contentAlignment = Alignment.Center,
    ) {
        SvgIcon(if (playing) Ic.PAUSE else Ic.PLAY, pal.onAccent, size = size * 0.38f, filled = true)
    }
}

@Composable
fun Pill(text: String, onClick: () -> Unit, selected: Boolean = false, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) pal.accent else Color.Transparent)
            .border(1.dp, if (selected) pal.accent else pal.line, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontFamily = Cinzel,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (selected) pal.onAccent else pal.text,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun OrnamentDivider(crossId: String, modifier: Modifier = Modifier, show: Boolean = true) {
    val pal = LocalPal.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(pal.line))
        if (show) {
            Spacer(Modifier.width(10.dp))
            SvgIcon(crossPath(crossId), pal.gold, size = 26.dp)
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f).height(1.dp).background(pal.line))
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, sub: String? = null) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Switch) { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontFamily = Garamond, fontSize = 18.sp, color = pal.text)
            if (sub != null) Text(sub, fontFamily = Garamond, fontSize = 14.sp, color = pal.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = pal.onAccent,
                checkedTrackColor = pal.accent,
                uncheckedThumbColor = pal.muted,
                uncheckedTrackColor = pal.bg,
                uncheckedBorderColor = pal.line,
            ),
        )
    }
}

@Composable
fun NavRow(title: String, value: String, onClick: () -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(pal.surface)
            .border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.text)
            Text(value, fontFamily = Garamond, fontSize = 15.sp, color = pal.muted)
        }
        SvgIcon(Ic.NEXT, pal.muted, size = 18.dp)
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButtonSvg(Ic.BACK, "Back", onBack)
        Text(title, fontFamily = Cinzel, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 2.sp, color = pal.accent)
    }
}

@Composable
fun LoadingBox(text: String = "Loading…") {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = pal.accent)
        Spacer(Modifier.height(12.dp))
        Text(text, fontFamily = Garamond, fontSize = 17.sp, color = pal.muted)
    }
}

@Composable
fun MessageBox(text: String, buttonText: String? = null, onButton: () -> Unit = {}) {
    val pal = LocalPal.current
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SvgIcon(Ic.BOOK, pal.gold, size = 40.dp)
        Spacer(Modifier.height(12.dp))
        Text(text, fontFamily = Garamond, fontSize = 18.sp, color = pal.text, textAlign = TextAlign.Center)
        if (buttonText != null) {
            Spacer(Modifier.height(16.dp))
            Pill(buttonText, onButton, selected = true)
        }
    }
}
