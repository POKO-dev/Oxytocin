/*
 * SPDX-FileCopyrightText: 2026 POKO-dev
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package chromahub.rhythm.app.infrastructure.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import chromahub.rhythm.app.infrastructure.offline.OfflineMediaDownloadManager

class OfflineDownloadStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        OfflineMediaDownloadManager.getInstance(context).cancel()
        OxytocinLiveUpdateController.cancelOfflineDownloadLiveUpdate(context)
    }
}
