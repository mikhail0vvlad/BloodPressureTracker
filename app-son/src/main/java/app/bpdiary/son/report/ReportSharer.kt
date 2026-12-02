package app.bpdiary.son.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import app.bpdiary.core.model.Person
import java.io.File
import java.nio.file.Files

fun reportFileName(period: ReportPeriod, ext: String, person: Person): String =
    "Дневник_АД_${person.labelRu}_${period.from}_${period.to}.$ext"

internal enum class ReportFileFormat(val label: String, val extension: String, val mime: String) {
    PDF("PDF", "pdf", "application/pdf"),
    XLSX("Excel", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

object ReportSharer {
    internal fun createFile(context: Context, report: Report, format: ReportFileFormat): File {
        val cache = File(context.cacheDir, "reports").apply { mkdirs() }
        val directory = Files.createTempDirectory(cache.toPath(), "diary-").toFile()
        val file = File(directory, reportFileName(report.period, format.extension, report.person))
        try {
            file.outputStream().buffered().use { out ->
                when (format) {
                    ReportFileFormat.PDF -> PdfReportWriter.write(report, out)
                    ReportFileFormat.XLSX -> XlsxReportWriter.write(report, out)
                }
            }
        } catch (error: Exception) {
            file.delete()
            directory.delete()
            throw error
        }
        return file
    }

    fun share(context: Context, file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Поделиться отчётом"))
    }
}
