package com.ascoding.cityguide.feature.places.location

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.ascoding.cityguide.model.GeoPoint
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.Foundation.NSError
import platform.darwin.NSObject

@Composable
internal actual fun rememberLocationRequester(onResult: (GeoPoint?) -> Unit): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    // remember держит сильную ссылку: CLLocationManager хранит delegate слабо
    val locator = remember { Locator { currentOnResult(it) } }
    return locator::request
}

private class Locator(
    private val onResult: (GeoPoint?) -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {

    private val manager = CLLocationManager()
    private var waiting = false

    fun request() {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
        waiting = true
        proceed()
    }

    private fun proceed() {
        when (manager.authorizationStatus) {
            // Продолжим в locationManagerDidChangeAuthorization, когда пользователь ответит
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusAuthorizedWhenInUse,
            kCLAuthorizationStatusAuthorizedAlways -> manager.requestLocation()
            else -> finish(null)
        }
    }

    private fun finish(point: GeoPoint?) {
        if (!waiting) return
        waiting = false
        onResult(point)
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        if (waiting) proceed()
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation
        finish(location?.coordinate?.useContents { GeoPoint(latitude, longitude) })
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = finish(null)
}
