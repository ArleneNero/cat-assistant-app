package com.example.core.rag
import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
/** Text PDFs are extracted locally; scanned-only PDFs fail safely and request OCR. */
object PdfRagImporter {
 fun extractChunks(context: Context, file: File, name: String): List<String> { PDFBoxResourceLoader.init(context.applicationContext); PDDocument.load(file).use { doc -> return (1..doc.numberOfPages).flatMap { page -> val stripper=PDFTextStripper(); stripper.startPage=page; stripper.endPage=page; RagChunker.chunkNote("Dokumen $name, halaman $page", stripper.getText(doc)).filter { it.length > 40 } }.ifEmpty { throw IllegalArgumentException("PDF tidak memiliki teks yang dapat dibaca. Gunakan PDF teks atau OCR.") } } }
}
