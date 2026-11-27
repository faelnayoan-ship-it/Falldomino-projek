package com.example.core

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.GeneratedScriptArtifact
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ScriptExportHelper {

    fun downloadSingleArtifact(context: Context, artifact: GeneratedScriptArtifact): Result<String> {
        return saveBytesToDownloads(
            context = context,
            fileName = artifact.fileName,
            mimeType = "text/plain",
            bytes = artifact.content.toByteArray(Charsets.UTF_8)
        )
    }

    fun downloadArtifactsAsZip(
        context: Context,
        artifacts: List<GeneratedScriptArtifact>,
        zipName: String = "NexCode_Roblox_Scripts_${System.currentTimeMillis() % 10000}.zip"
    ): Result<String> {
        return runCatching {
            val baos = ByteArrayOutputStream()
            val usedNames = mutableSetOf<String>()
            ZipOutputStream(baos).use { zos ->
                for (artifact in artifacts) {
                    var entryName = artifact.fileName
                    var counter = 2
                    while (!usedNames.add(entryName)) {
                        val base = artifact.fileName.substringBeforeLast('.')
                        val ext = artifact.fileName.substringAfterLast('.', "luau")
                        entryName = "${base}_$counter.$ext"
                        counter++
                    }
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(artifact.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            saveBytesToDownloads(
                context = context,
                fileName = zipName,
                mimeType = "application/zip",
                bytes = baos.toByteArray()
            ).getOrThrow()
        }
    }

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Result<String> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/NexCodeStudio")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Gagal membuat file di folder Downloads.")
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Gagal menulis file ke Downloads.")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Tersimpan di Downloads/NexCodeStudio/$fileName"
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "NexCodeStudio")
                if (!dir.exists()) dir.mkdirs()
                val outFile = File(dir, fileName)
                outFile.writeBytes(bytes)
                "Tersimpan di ${outFile.absolutePath}"
            }
        }
    }
}
