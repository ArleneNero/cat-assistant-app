package com.example.core.rag

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder.TextEmbedderOptions

/**
 * Standard interface for Local Embedding Service.
 */
interface EmbeddingService : EmbeddingGateway {
    fun getStatus(): String
}

/**
 * Local Embedding Service implementing the standard [EmbeddingService] and [EmbeddingGateway] interfaces.
 * Uses MediaPipe Text Embedder to locally generate L2-normalized embeddings.
 */
class MediaPipeEmbeddingService(private val context: Context) : EmbeddingService {
    
    private val tag = "MediaPipeEmbeddingService"
    private var textEmbedder: TextEmbedder? = null
    private var isInitialized = false
    private var initializationError: String? = null
    private var actualDimension: Int = 768 // Default requested dimension, will adapt if model is loaded

    init {
        try {
            // Proposed model path in assets
            val modelPath = "universal_sentence_encoder.tflite"
            val assetExists = try {
                context.assets.list("")?.contains(modelPath) == true
            } catch (e: Exception) {
                false
            }

            if (assetExists) {
                Log.d(tag, "Found model asset: $modelPath. Attempting MediaPipe initialization.")
                val baseOptions = BaseOptions.builder()
                    .setModelAssetPath(modelPath)
                    .build()
                
                val options = TextEmbedderOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setQuantize(false)
                    .setL2Normalize(true) // Enforce L2 Normalization
                    .build()

                textEmbedder = TextEmbedder.createFromOptions(context, options)
                isInitialized = true
                
                // Perform a test embed to determine model's actual output dimension
                val testEmbed = textEmbedder?.embed("test")
                val firstEmbedding = testEmbed?.embeddingResult()?.embeddings()?.firstOrNull()
                if (firstEmbedding != null) {
                    val values = firstEmbedding.floatEmbedding()
                    if (values != null && values.isNotEmpty()) {
                        actualDimension = values.size
                        Log.i(tag, "MediaPipe TextEmbedder initialized successfully with dimension $actualDimension")
                    }
                }
            } else {
                initializationError = "Asset '$modelPath' not found. Semantic retrieval disabled; using lexical-only mode."
                Log.w(tag, initializationError ?: "Semantic retrieval disabled")
            }
        } catch (e: Exception) {
            initializationError = "MediaPipe init error: ${e.message}"
            Log.e(tag, "Initialization failed. Falling back.", e)
            textEmbedder = null
            isInitialized = false
        }
    }

    override fun getModelName(): String {
        return if (isInitialized) "MediaPipe Local (USE)" else "Lexical-only"
    }

    override fun supportsSemantic(): Boolean = isInitialized

    override fun getVersion(): Int = 2

    override fun getStatus(): String {
        return if (isInitialized) {
            "Active (MediaPipe, Dimension: $actualDimension)"
        } else {
            "Lexical-only (Reason: ${initializationError ?: "Unknown"})"
        }
    }

    override suspend fun generateEmbedding(text: String): FloatArray {
        if (isInitialized && textEmbedder != null) {
            try {
                val result = textEmbedder?.embed(text)
                val embedding = result?.embeddingResult()?.embeddings()?.firstOrNull()
                if (embedding != null) {
                    val floatArray = embedding.floatEmbedding()
                    if (floatArray != null && floatArray.isNotEmpty()) {
                        return floatArray
                    }
                }
            } catch (e: Exception) {
                initializationError = "Semantic embedding failed: ${e.message}. Using lexical-only mode."
                isInitialized = false
                textEmbedder = null
                Log.e(tag, "MediaPipe embedding generation failed; switching to lexical-only.", e)
            }
        }

        // Missing/invalid models are honestly lexical-only. Never manufacture a
        // character vector and call it a semantic embedding.
        return FloatArray(0)
    }

}
