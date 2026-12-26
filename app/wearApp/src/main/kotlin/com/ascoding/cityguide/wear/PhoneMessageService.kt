package com.ascoding.cityguide.wear

import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ascoding.cityguide.feature.places.WatchProtocol
import com.ascoding.cityguide.model.Place
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Принимает место с телефона. Система запускает службу сама, даже когда приложение закрыто.
 * Открыть экран из фона Wear OS не даёт, поэтому закрытое приложение зовёт уведомлением.
 */
class PhoneMessageService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path != WatchProtocol.NAVIGATE_PATH) return
        val place = WatchProtocol.decode(event.data) ?: return
        if (MainActivity.isShown || !canNotify()) {
            // Приложение на экране — просто меняем маршрут. Без разрешения на уведомления пробуем открыть напрямую
            startActivity(MainActivity.navigateIntent(this, place))
        } else {
            notify(place)
        }
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission") // проверено в canNotify
    private fun notify(place: Place) {
        val manager = NotificationManagerCompat.from(this)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Маршрут с телефона", NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            this,
            0,
            MainActivity.navigateIntent(this, place),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Маршрут с телефона")
            .setContentText(place.name)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .addAction(0, "Построить маршрут", open)
            .setAutoCancel(true)
            .build()
        // Одно уведомление на все: новое место заменяет прежнее
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL = "route_from_phone"
        private const val NOTIFICATION_ID = 1

        /** Маршрут открыли — уведомление больше не нужно. */
        fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
