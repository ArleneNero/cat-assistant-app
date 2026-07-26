# Roadmap: Extending Local MediaPipe RAG to Multi-Source Entities

This document outlines the architecture, implementation, and future phases for the local-first, privacy-respecting Retrieval-Augmented Generation (RAG) pipeline powered by **MediaPipe Text Embedder** in the Cat Assistant application.

---

## 1. Vision & Architectural Goals

To avoid expensive token usage, high latency, and cloud dependencies, Cat Assistant performs all embedding generation and similarity calculations **entirely on-device**. 

By migrating from a mocked embedding setup to a production-ready **MediaPipe Text Embedder** pipeline, the app indexes multiple local database tables (Notes, Transactions, and Todo Tasks) into a unified vector search space (`rag_chunks`), allowing assistant roles to answer queries with precise, contextually rich facts.

### Core Objectives:
*   **Zero-Cost Vector Search**: Local CPU/GPU-accelerated vector generation.
*   **Unified Abstraction**: A single, clean indexing pipeline for multiple domain entities.
*   **Contextual Filtering**: Semantic search narrowed by role, assistant name, and source context to guarantee safety and compliance.
*   **Graceful Degraded States**: Robust fallback modes ensuring zero crashes if the ML model is missing or incompatible.

---

## 2. The `IndexableContent` Interface

To allow generic multi-source indexing, we defined a common abstraction. Any Room entity or data class that implements `IndexableContent` can be automatically chunked, embedded, and written to the `rag_chunks` database table.

```kotlin
package com.example.core.rag

interface IndexableContent {
    fun getAssistantId(): String
    fun getRoleId(): String
    fun getSourceType(): String
    fun getSourceId(): String
    fun getRoomId(): Int?
    fun toIndexableChunks(): List<String>
}
```

### Entity Implementations:

1.  **Notes (`Note`)**:
    *   **Source Type**: `"Note"`
    *   **Chunking Strategy**: Sentence-level or word-limit sliding window chunking via `RagChunker.chunkNote(title, content)`.
2.  **Finance Transactions (`TransactionEntity`)**:
    *   **Source Type**: `"Transaction"`
    *   **Chunking Strategy**: Concise structured text representing the type, amount, categories, and description (e.g. `"[Transaction] Pengeluaran sebesar Rp 15000 untuk makan siang"`).
3.  **Todo Tasks (`TodoTask`)**:
    *   **Source Type**: `"TodoTask"`
    *   **Chunking Strategy**: Structured summaries containing title, priority, due date, status, and related notes.

---

## 3. Graceful Handling of Unverified ML Assumptions

Since the exact `.tflite` embedding model is finalized during deployment, the pipeline is engineered around **six critical unverified assumptions**:

| Assumption | Risk | Mitigation Strategy |
| :--- | :--- | :--- |
| **Dimension = 768** | Incompatible model dimensions could crash vector similarity operations. | The `EmbeddingService` dynamically queries the loaded model's dimensions at runtime (`floatEmbedding().size`). Fallbacks adapt to match this size. |
| **Model Compatibility** | The `.tflite` model might fail to load due to missing Metadata or incompatible graph. | Wrapped in try-catch with a robust **Deterministic Pseudo-Embedding Fallback Generator** that maintains mathematical stability. |
| **Bahasa Indonesia Support** | English-centric tokenizers skew semantic similarity for Indonesian input. | Future roadmap plans for evaluation of multilingual models (e.g., LaBSE or multilingual Universal Sentence Encoder). |
| **Lightweight on Android** | Heavy BERT models (100MB+) trigger Out-Of-Memory (OOM) errors or heat on budget devices. | Limit assets to quantized models (<30MB) and delegate work to background threads via Coroutines `Dispatchers.IO`. |
| **Internal Tokenizer** | Mismatched vocabularies yield low-quality representation vectors. | Ensure the selected model is compiled with an embedded MediaPipe Text Embedder-compatible vocabulary file. |
| **Vector Normalization** | Cosine similarity requires normalized vectors to avoid scale bias. | Enforced by enabling `setL2Normalize(true)` on options; custom fallback vectors are explicitly normalized using L2-norm calculations. |

---

## 4. Multi-Phase Roadmap

```
  ┌─────────────────────────────────────────────────────────────┐
  │ PHASE 1: Core Integration (Done)                           │
  │ - Added MediaPipe task-text dependency                      │
  │ - Created robust EmbeddingService with fallback mode        │
  └──────────────────────────────┬──────────────────────────────┘
                                 │
                                 ▼
  ┌─────────────────────────────────────────────────────────────┐
  │ PHASE 2: Unified Interface & Indexing (Done)                │
  │ - Created IndexableContent abstraction                      │
  │ - Implemented for Note, TransactionEntity, and TodoTask     │
  │ - Hooked into manual creation & AI-session completion       │
  └──────────────────────────────┬──────────────────────────────┘
                                 │
                                 ▼
  ┌─────────────────────────────────────────────────────────────┐
  │ PHASE 3: Role-Specific Semantic Retrieval (Done)            │
  │ - Extended speakWithGemini to query RAG for Notes, Finance  │
  │ - Added dynamic filterSourceType based on active assistant  │
  │ - Full visual status tracking via RagInspector debug screen │
  └──────────────────────────────┬──────────────────────────────┘
                                 │
                                 ▼
  ┌─────────────────────────────────────────────────────────────┐
  │ PHASE 4: Event Entity Expansion & Offline Calendar (Future) │
  │ - Implement IndexableContent for CatEvent                   │
  │ - Index offline calendar schedules, location & trigger times │
  └──────────────────────────────┬──────────────────────────────┘
                                 │
                                 ▼
  ┌─────────────────────────────────────────────────────────────┐
  │ PHASE 5: Model Selection & Indonesian Fine-Tuning          │
  │ - Test 'universal_sentence_encoder_multilingual.tflite'     │
  │ - Benchmark latency and CPU/GPU resource usage on Android   │
  └─────────────────────────────────────────────────────────────┘
```

### Future Execution Details (Phases 4 & 5):

#### Phase 4: Event RAG Indexing
To add calendar support to the RAG vector space:
1.  Extend `/app/src/main/java/com/example/data/local/Entities.kt` to make `CatEvent` implement `IndexableContent`.
2.  Define `toIndexableChunks()` for events to generate formatted segments such as:
    `"[CatEvent] Acara: Rapat Bulanan pada tanggal 15 Juli jam 10:00 di Ruang Direksi. Catatan: membawa laporan."`
3.  Trigger indexing inside `EventViewModelHelper.kt` whenever an event is inserted or updated.

#### Phase 5: Local Model Verification Checklist
When a physical model file is added to `app/src/main/assets/universal_sentence_encoder.tflite`:
*   Verify loading time on budget Android devices is below 500ms.
*   Validate that `EmbeddingService` detects the model file, transitions from `Fallback` to `Active` status, and updates the RAG Inspector UI dynamically.
*   Assess cosine similarity thresholds (e.g. increase threshold to `0.60` or decrease to `0.40` depending on the multilingual model's separation density).
