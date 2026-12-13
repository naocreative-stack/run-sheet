package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant

internal class ImportsScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
) : SimpleLightScreen<Unit>(activity) {
    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val result = ui.library?.lastImport
        SheetPage("Imports") {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    ui.checkingImports -> Message("Checking uploads…")
                    ui.importError != null -> Message(ui.importError.orEmpty())
                    result == null -> Message("Upload a Run Sheet JSON file through the Light Dashboard.")
                    else -> {
                        LightText(result.message, variant = LightTextVariant.Subheading)
                        result.problems.forEach { Message(it) }
                    }
                }
            }
            Action("Check uploads", enabled = !ui.checkingImports, primary = true) {
                model.checkUploads(includeUnchanged = true)
            }
            Action("Done") { goBack() }
        }
    }
}
