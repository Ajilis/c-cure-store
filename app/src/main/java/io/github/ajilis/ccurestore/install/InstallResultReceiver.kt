package io.github.ajilis.ccurestore.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import io.github.ajilis.ccurestore.R

class InstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val packageName = intent.getStringExtra(EXTRA_TARGET_PACKAGE) ?: return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val systemMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null) {
                    InstallEvents.requestConfirmation(packageName, confirm)
                } else {
                    InstallEvents.emit(InstallEvent.Failure(packageName, context.getString(R.string.install_failed)))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> InstallEvents.emit(InstallEvent.Success(packageName))
            PackageInstaller.STATUS_FAILURE_ABORTED -> InstallEvents.emit(InstallEvent.Cancelled(packageName))
            else -> InstallEvents.emit(InstallEvent.Failure(packageName, describe(context, status, systemMessage)))
        }
    }

    private fun describe(context: Context, status: Int, systemMessage: String?): String {
        val res = when (status) {
            PackageInstaller.STATUS_FAILURE_BLOCKED -> R.string.install_failed_blocked
            PackageInstaller.STATUS_FAILURE_CONFLICT -> R.string.install_failed_conflict
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> R.string.install_failed_incompatible
            PackageInstaller.STATUS_FAILURE_INVALID -> R.string.install_failed_invalid
            PackageInstaller.STATUS_FAILURE_STORAGE -> R.string.install_failed_storage
            else -> R.string.install_failed
        }
        val base = context.getString(res)
        return if (systemMessage.isNullOrBlank()) base else "$base ($systemMessage)"
    }

    companion object {
        private const val ACTION_INSTALL_STATUS = "io.github.ajilis.ccurestore.action.INSTALL_STATUS"
        private const val EXTRA_TARGET_PACKAGE = "io.github.ajilis.ccurestore.extra.TARGET_PACKAGE"

        fun statusReceiver(context: Context, sessionId: Int, packageName: String): IntentSender {
            val intent = Intent(context, InstallResultReceiver::class.java)
                .setAction(ACTION_INSTALL_STATUS)
                .putExtra(EXTRA_TARGET_PACKAGE, packageName)
            // MUTABLE : le système doit pouvoir ajouter EXTRA_STATUS à l'intent (intent explicite).
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            return PendingIntent.getBroadcast(context, sessionId, intent, flags).intentSender
        }
    }
}
