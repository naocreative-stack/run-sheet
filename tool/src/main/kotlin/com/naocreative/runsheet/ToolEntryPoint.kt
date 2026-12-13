package com.naocreative.runsheet

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.LightJob
import com.thelightphone.sdk.LightJobHandler
import com.thelightphone.sdk.LightJobResult
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import com.thelightphone.toolmanager.JobSpec
import java.io.IOException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.SerializationException

private const val CHECK_IMPORTS = "check-run-sheet-imports"

@EntryPoint
object ToolEntryPoint : LightEntryPoint {
    internal val uploadsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun getToolManagerManifest() = ClientToolManifest(
        title = "Run Sheet",
        roots = listOf(
            ClientLeafNode(
                FileBrowserSpec(
                    label = "Upload run sheets",
                    path = IMPORT_INBOX,
                    headerText = "Upload a JSON file exported by the Run Sheet editor. Open Run Sheet on the phone to import it, or use Check imports here.",
                ),
                canBeBackedUp = false,
            ),
            ClientLeafNode(
                JobSpec(
                    label = "Check imports",
                    path = CHECK_IMPORTS,
                    headerText = "Validate the uploaded files and see the result. Existing runs and progress are kept.",
                    buttonText = "Check imports",
                ),
            ),
        ),
    )

    override suspend fun onToolManagerDataUpdate() {
        uploadsChanged.emit(Unit)
    }
}

@LightJob(CHECK_IMPORTS)
val checkRunSheetImports: LightJobHandler = { context, _ ->
    try {
        val result = requireNotNull(
            RunSheetImporter.importFiles(context.fileShare, RunLibraryStore(context.dataStore), includeUnchanged = true),
        )
        if (result.rejected > 0) {
            LightJobResult.Error((listOf(result.message) + result.problems).joinToString("\n"))
        } else {
            LightJobResult.Success(outputFilePath = null, message = result.message)
        }
    } catch (_: IOException) {
        LightJobResult.Error("Could not read or save the upload. Try Check imports again.")
    } catch (_: SerializationException) {
        LightJobResult.Error("Your saved runs could not be read.")
    }
}
