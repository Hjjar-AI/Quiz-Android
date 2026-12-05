package com.mukhtabir.android.core

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class NetworkMonitorTest {
    @Test fun `internet capability becomes online after validation and goes offline on loss`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val shadow = shadowOf(manager)
        val network = requireNotNull(manager.activeNetwork)
        val unvalidated = ShadowNetworkCapabilities.newInstance()
        shadowOf(unvalidated).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadow.setNetworkCapabilities(network, unvalidated)
        val monitor = NetworkMonitor(context)
        val callback = shadow.networkCallbacks.single()
        assertFalse(monitor.isOnline.value)
        callback.onAvailable(network)
        assertFalse(monitor.isOnline.value)

        val validated = ShadowNetworkCapabilities.newInstance()
        shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadow.setNetworkCapabilities(network, validated)
        callback.onCapabilitiesChanged(network, validated)
        assertTrue(monitor.isOnline.value)
        assertTrue(NetworkMonitor(context).isOnline.value)

        shadow.setDefaultNetworkActive(false)
        assertNull(manager.activeNetwork)
        callback.onLost(network)
        assertFalse(monitor.isOnline.value)
    }
}
