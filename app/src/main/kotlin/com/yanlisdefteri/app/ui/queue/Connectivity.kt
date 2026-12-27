package com.yanlisdefteri.app.ui.queue

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

interface Connectivity {
    val online: Flow<Boolean>
}

/** "Bağlı" değil "internete erişiyor" bilgisini verir; giriş sayfalı ağlar çevrimdışı sayılır. */
class AndroidConnectivity(
    context: Context,
) : Connectivity {
    private val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    override val online: Flow<Boolean> =
        callbackFlow {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        trySend(isValidated(networkCapabilities))
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }
                }
            // Ağ hiç yoksa geri çağrı gelmez, ilk değer elle verilir.
            trySend(isValidated(manager.getNetworkCapabilities(manager.activeNetwork)))
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged().conflate()

    private fun isValidated(capabilities: NetworkCapabilities?): Boolean =
        capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}
