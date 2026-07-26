package com.example.ui.chat

import com.example.core.rag.IndexableContent
import com.example.data.local.Note
import com.example.data.local.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RequestContextIdentityTest {

    @Test
    fun legacyRoleLabelsNormalizeToEnumNames() {
        assertEquals(DomainRole.FINANCE, DomainRole.fromRoleString("Keuangan"))
        assertEquals(DomainRole.TODO, DomainRole.fromRoleString("Tugas"))
        assertEquals(DomainRole.TODO, DomainRole.fromRoleString("To-do"))
        assertEquals(DomainRole.NOTES, DomainRole.fromRoleString("Catatan"))
        assertEquals(DomainRole.EVENT, DomainRole.fromRoleString("Event"))
    }

    @Test
    fun mentionFixesTargetRoleForWholeRequest() {
        val context = buildRequestContext(
            requestId = "request-1",
            mode = InteractionMode.ASK,
            activeRole = DomainRole.FINANCE,
            mentionedRole = DomainRole.NOTES,
            personaId = "Joy",
            roomId = 7,
            write = WriteContext(folderId = 12)
        )

        assertEquals(DomainRole.FINANCE, context.activeRole)
        assertEquals(DomainRole.NOTES, context.targetRole)
        assertEquals("Joy", context.personaId)
    }

    @Test
    fun selectedFolderDoesNotOverrideActiveRole() {
        val context = buildRequestContext(
            requestId = "request-2",
            mode = InteractionMode.ASK,
            activeRole = DomainRole.FINANCE,
            mentionedRole = null,
            personaId = "Xiaomimi",
            roomId = 3,
            write = WriteContext(folderId = 99)
        )

        assertEquals(DomainRole.FINANCE, context.targetRole)
        assertEquals(99, context.write.folderId)
    }

    @Test
    fun defaultQueryScopeIncludesAllActiveRoomsAndSelectionsAreUnbounded() {
        val scope = QueryScope()
        assertEquals(RoomScope.ALL_ACTIVE, scope.roomScope)
        assertNull(scope.walletIds)
        assertNull(scope.folderIds)
        assertNull(scope.projectIds)
        assertNull(scope.calendarIds)
    }

    @Test
    fun personaRenameDoesNotChangeIndexOwner() {
        val transaction = TransactionEntity(
            roomId = 1,
            walletId = 1,
            categoryId = null,
            type = "Pengeluaran",
            amount = 10_000,
            description = "Makan",
            assistantId = "Nama Persona Lama",
            roleId = "Keuangan"
        )
        val note = Note(title = "Ide", content = "Isi")

        assertEquals(IndexableContent.OWNER_ID, transaction.retrieveAssistantId())
        assertEquals("FINANCE", transaction.retrieveRoleId())
        assertEquals(IndexableContent.OWNER_ID, note.retrieveAssistantId())
        assertEquals("NOTES", note.retrieveRoleId())
    }
}
