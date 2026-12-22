package io.github.leistdev.gogdz.data.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.leistdev.gogdz.GogdzApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val textbookId = intent.getStringExtra(DownloadNotifications.EXTRA_TEXTBOOK_ID) ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                (context.applicationContext as GogdzApp).container.offlineDownloadManager.cancelDownload(textbookId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
