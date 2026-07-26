package com.example.core.rag

interface IndexableContent {
    fun retrieveAssistantId(): String
    fun retrieveRoleId(): String
    fun retrieveSourceType(): String
    fun retrieveSourceId(): String
    fun retrieveRoomId(): Int?
    fun toIndexableChunks(): List<String>

    companion object {
        const val OWNER_ID = "cat_assistant"

        fun normalizeRoleId(value: String?): String = when (value?.trim()?.uppercase()) {
            "FINANCE", "KEUANGAN" -> "FINANCE"
            "TODO", "TO-DO", "TUGAS" -> "TODO"
            "EVENT" -> "EVENT"
            "NOTES", "CATATAN" -> "NOTES"
            else -> "NOTES"
        }
    }
}
