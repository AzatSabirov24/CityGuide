package com.ascoding.cityguide.feature.places.location

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.ascoding.cityguide.model.GeoPoint

private val permissions = arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)

@Composable
internal actual fun rememberLocationRequester(onResult: (GeoPoint?) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPermission(context)) fetchLocation(context, onResult) else onResult(null)
    }
    return {
        // Достаточно и приблизительной геолокации: не переспрашиваем, если дана только она
        if (hasPermission(context)) fetchLocation(context, onResult) else launcher.launch(permissions)
    }
}

private fun hasPermission(context: Context): Boolean = permissions.any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@SuppressLint("MissingPermission") // проверено в hasPermission
private fun fetchLocation(context: Context, onResult: (GeoPoint?) -> Unit) {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    // Спрашиваем всех и берём первый ответ: fused в экономном режиме не включает GPS,
    // и без сетевой геолокации один он ничего не вернёт.
    // "fused" — LocationManager.FUSED_PROVIDER, константа доступна только с API 31
    val providers = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        .filter { it in manager.allProviders && manager.isProviderEnabled(it) }
    if (providers.isEmpty()) return onResult(null)

    val cancellation = CancellationSignal()
    var pending = providers.size
    var done = false
    providers.forEach { provider ->
        // Все ответы приходят в главный поток, синхронизация не нужна
        LocationManagerCompat.getCurrentLocation(
            manager, provider, cancellation, ContextCompat.getMainExecutor(context),
        ) { location ->
            pending--
            if (!done && (location != null || pending == 0)) {
                done = true
                cancellation.cancel()
                onResult(location?.let { GeoPoint(it.latitude, it.longitude) })
            }
        }
    }
}
