package io.github.leistdev.gogdz.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook

@Composable
fun offlineStatusLabel(offline: OfflineTextbook): String = when (offline.status) {
    OfflineStatus.WAITING_NETWORK -> stringResource(R.string.offline_waiting)
    OfflineStatus.DOWNLOADING -> {
        if (offline.totalTasks > 0) {
            stringResource(R.string.offline_downloading) + " " +
                stringResource(R.string.offline_progress, offline.doneTasks, offline.totalTasks)
        } else {
            stringResource(R.string.offline_downloading)
        }
    }
    OfflineStatus.DOWNLOADED -> stringResource(R.string.offline_done)
    OfflineStatus.ERROR -> stringResource(R.string.offline_error)
}
