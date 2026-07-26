package com.example.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Description

/**
 * Interface that enforces architectural consistency across all role-specific dashboards.
 * This simplifies adding new roles or views while maintaining uniform navigation and structure.
 */
interface RoleDashboard {
    val roleName: String
    val icon: ImageVector

    @Composable
    fun Content(
        state: ChatUiState.Success,
        viewModel: ChatViewModel,
        onBack: () -> Unit
    )
}

/**
 * Implementation of [RoleDashboard] for the Finance (Keuangan) role.
 */
object FinanceDashboard : RoleDashboard {
    override val roleName: String = "Keuangan"
    override val icon: ImageVector = Icons.Default.AccountBalanceWallet

    @Composable
    override fun Content(
        state: ChatUiState.Success,
        viewModel: ChatViewModel,
        onBack: () -> Unit
    ) {
        KeuanganDashboardScreen(state, viewModel, onBack)
    }
}

/**
 * Implementation of [RoleDashboard] for the To-do (Tugas) role.
 */
object TodoDashboard : RoleDashboard {
    override val roleName: String = "To-do"
    override val icon: ImageVector = Icons.Default.CheckCircle

    @Composable
    override fun Content(
        state: ChatUiState.Success,
        viewModel: ChatViewModel,
        onBack: () -> Unit
    ) {
        TodoDashboardScreen(state, viewModel, onBack)
    }
}

/**
 * Implementation of [RoleDashboard] for the Event (Kalender) role.
 */
object EventDashboard : RoleDashboard {
    override val roleName: String = "Event"
    override val icon: ImageVector = Icons.Default.Event

    @Composable
    override fun Content(
        state: ChatUiState.Success,
        viewModel: ChatViewModel,
        onBack: () -> Unit
    ) {
        EventDashboardScreen(state, viewModel, onBack)
    }
}

/**
 * Implementation of [RoleDashboard] for the Catatan (Catatan) role.
 */
object CatatanDashboard : RoleDashboard {
    override val roleName: String = "Catatan"
    override val icon: ImageVector = Icons.Default.Description

    @Composable
    override fun Content(
        state: ChatUiState.Success,
        viewModel: ChatViewModel,
        onBack: () -> Unit
    ) {
        CatatanDashboardScreen(state, viewModel, onBack)
    }
}

/**
 * Centralized registry of all role dashboards to decouple [DashboardScreen]
 * from specific implementations and ensure easy extensibility.
 */
object DashboardRegistry {
    val dashboards: List<RoleDashboard> = listOf(
        FinanceDashboard,
        TodoDashboard,
        EventDashboard,
        CatatanDashboard
    )

    fun getDashboardForRole(roleName: String): RoleDashboard {
        return dashboards.firstOrNull { it.roleName.equals(roleName, ignoreCase = true) }
            ?: FinanceDashboard
    }
}
