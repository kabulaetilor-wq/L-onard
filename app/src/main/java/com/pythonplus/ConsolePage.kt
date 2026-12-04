package com.pythonplus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun ConsolePage(c: ConsoleController) {
    Column(Modifier.fillMaxSize().background(PP.consoleBg)) {
        TopBar {
            T("Console", 18, bold = true, modifier = Modifier.weight(1f).padding(start = 8.dp))
            IconBtn(Icons.Stop, "Interrompre la commande") { c.interrupt() }
            IconBtn(Icons.Restart, "Redémarrer la session") { c.restart() }
        }
        Row(
            Modifier.fillMaxWidth().background(PP.surface).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Chip("Python", c.mode == "python") { c.setMode("python") }
            Chip("Shell", c.mode == "shell") { c.setMode("shell") }
        }
        AndroidView(factory = { c.view() }, modifier = Modifier.weight(1f).fillMaxWidth())
    }
}
