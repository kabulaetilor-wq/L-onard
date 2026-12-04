@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.pythonplus

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Texte avec les polices de Python Plus. */
@Composable
fun T(
    text: String,
    size: Int = 15,
    color: Color = PP.text,
    bold: Boolean = false,
    mono: Boolean = false,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontFamily = if (mono) PP.mono else if (bold) PP.uiBold else PP.ui,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align
    )
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, tint: Color = PP.secondary, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun TopBar(content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(PP.surface)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
        HorizontalDivider(color = PP.border)
    }
}

@Composable
fun RunButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PP.accent, contentColor = PP.onAccent),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
        modifier = Modifier.height(44.dp)
    ) {
        Icon(Icons.Play, contentDescription = null, tint = PP.onAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        T("Exécuter", 14, PP.onAccent, bold = true, maxLines = 1)
    }
}

@Composable
fun SmallBtn(text: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) PP.accent else PP.border,
            contentColor = if (primary) PP.onAccent else PP.text,
            disabledContainerColor = PP.alt,
            disabledContentColor = PP.muted
        ),
        contentPadding = PaddingValues(horizontal = 14.dp),
        modifier = Modifier.height(40.dp)
    ) {
        T(text, 14, if (primary) PP.onAccent else PP.text, bold = true, maxLines = 1)
    }
}

@Composable
fun SectionTitle(text: String) {
    T(
        text.uppercase(), 12, PP.secondary, bold = true,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
fun Hint(text: String) {
    T(text, 14, PP.muted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp))
}

@Composable
fun ListRow(
    title: String,
    sub: String = "",
    onClick: (() -> Unit)? = null,
    onLong: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val tap = if (onClick != null || onLong != null) {
        Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLong)
    } else {
        Modifier
    }
    Column {
        Row(
            Modifier.fillMaxWidth().then(tap).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                T(title, 15)
                if (sub.isNotEmpty()) T(sub, 13, PP.muted)
            }
            if (trailing != null) trailing()
        }
        HorizontalDivider(color = PP.border)
    }
}

@Composable
fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListRow(title, sub, onClick = { onChange(!checked) }, trailing = {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PP.onAccent, checkedTrackColor = PP.accent,
                uncheckedThumbColor = PP.muted, uncheckedTrackColor = PP.alt, uncheckedBorderColor = PP.border
            )
        )
    })
}

@Composable
fun Chip(text: String, active: Boolean, mono: Boolean = false, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.height(40.dp).clip(shape)
            .background(if (active) PP.alt else Color.Transparent)
            .border(1.dp, if (active) PP.secondary else PP.border, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        T(text, 13, if (active) PP.text else PP.muted, mono = mono, maxLines = 1)
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    autoFocus: Boolean = false
) {
    val shape = RoundedCornerShape(10.dp)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    Box(
        modifier.height(44.dp).clip(shape).background(PP.alt).border(1.dp, PP.border, shape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) T(hint, 15, PP.muted, mono = mono, maxLines = 1)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(
                color = PP.text, fontSize = 15.sp, fontFamily = if (mono) PP.mono else PP.ui
            ),
            cursorBrush = SolidColor(PP.accent),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
    }
}

// ------------------------------------------------------------------ fenêtres

class PromptSpec(val title: String, val initial: String, val onOk: (String) -> Unit)

@Composable
fun PromptDialog(title: String, initial: String, message: String = "", onOk: (String) -> Unit, onCancel: () -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = PP.alt,
        title = { T(title, 18, bold = true) },
        text = {
            Column {
                if (message.isNotEmpty()) {
                    T(message, 14, PP.muted)
                    Spacer(Modifier.height(8.dp))
                }
                Field(v, { v = it }, "", Modifier.fillMaxWidth(), autoFocus = true)
            }
        },
        confirmButton = { TextButton(onClick = { onOk(v.trim()) }) { T("OK", 14, PP.accent, bold = true) } },
        dismissButton = { TextButton(onClick = onCancel) { T("Annuler", 14, PP.muted) } }
    )
}

@Composable
fun ConfirmDialog(
    title: String, message: String, confirm: String, danger: Boolean = false,
    onConfirm: () -> Unit, onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = PP.alt,
        title = { T(title, 18, bold = true) },
        text = { if (message.isNotEmpty()) T(message, 14, PP.muted) },
        confirmButton = {
            TextButton(onClick = onConfirm) { T(confirm, 14, if (danger) PP.danger else PP.accent, bold = true) }
        },
        dismissButton = { TextButton(onClick = onCancel) { T("Annuler", 14, PP.muted) } }
    )
}

@Composable
fun ChoiceDialog(title: String, labels: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PP.alt,
        title = { T(title, 18, bold = true) },
        text = {
            Column {
                labels.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(i) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = i == selected,
                            onClick = { onPick(i) },
                            colors = RadioButtonDefaults.colors(selectedColor = PP.accent, unselectedColor = PP.muted)
                        )
                        Spacer(Modifier.width(8.dp))
                        T(label, 15)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { T("Annuler", 14, PP.muted) } }
    )
}

class SheetAction(val icon: ImageVector, val label: String, val danger: Boolean = false, val run: () -> Unit)

@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PP.alt) {
        T(title, 16, bold = true, maxLines = 1, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        for (a in actions) {
            Row(
                Modifier.fillMaxWidth().clickable {
                    onDismiss()
                    a.run()
                }.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    a.icon, contentDescription = null,
                    tint = if (a.danger) PP.danger else PP.secondary, modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(16.dp))
                T(a.label, 15, if (a.danger) PP.danger else PP.text)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Fenêtre demandée par un script (messagebox, saisie...) : kind = info, yesno ou text. */
class DialogSpec(
    val kind: String, val title: String, val message: String, val initial: String,
    val done: (String) -> Unit
)

@Composable
fun BridgeDialog(spec: DialogSpec, onClosed: () -> Unit) {
    fun finish(r: String) {
        onClosed()
        spec.done(r)
    }
    when (spec.kind) {
        "info" -> AlertDialog(
            onDismissRequest = {},
            containerColor = PP.alt,
            title = { T(spec.title, 18, bold = true) },
            text = { T(spec.message, 14, PP.muted) },
            confirmButton = { TextButton(onClick = { finish("ok") }) { T("OK", 14, PP.accent, bold = true) } }
        )
        "yesno" -> AlertDialog(
            onDismissRequest = {},
            containerColor = PP.alt,
            title = { T(spec.title, 18, bold = true) },
            text = { T(spec.message, 14, PP.muted) },
            confirmButton = { TextButton(onClick = { finish("yes") }) { T("Oui", 14, PP.accent, bold = true) } },
            dismissButton = { TextButton(onClick = { finish("no") }) { T("Non", 14, PP.muted) } }
        )
        else -> PromptDialog(
            title = spec.title, initial = spec.initial, message = spec.message,
            onOk = { finish(it) }, onCancel = { finish("__PP_CANCEL__") }
        )
    }
}

// ------------------------------------------------------------------ barre du bas

@Composable
fun BottomNav(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf(
        "Code" to Icons.NavCode, "Fichiers" to Icons.NavFiles, "Console" to Icons.NavConsole,
        "Outils" to Icons.NavTools, "Réglages" to Icons.NavSettings
    )
    Column {
        HorizontalDivider(color = PP.border)
        NavigationBar(containerColor = PP.surface, tonalElevation = 0.dp) {
            items.forEachIndexed { i, item ->
                NavigationBarItem(
                    selected = tab == i,
                    onClick = { onTab(i) },
                    icon = { Icon(item.second, contentDescription = item.first, modifier = Modifier.size(24.dp)) },
                    label = { T(item.first, 11, if (tab == i) PP.accent else PP.muted, bold = true, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = PP.accent, unselectedIconColor = PP.muted, indicatorColor = PP.alt
                    )
                )
            }
        }
    }
}
