package com.example.firsttest.auth

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CompletableDeferred

class LocalNetworkDeniedException : Exception("ACCESS_LOCAL_NETWORK denied")

/** Спрашивает доступ к локальной сети, без которого Android 17 не пускает к серверу. Создавать в onCreate. */
class LocalNetworkAccess(private val activity: ComponentActivity) {
    private var answer: CompletableDeferred<Boolean>? = null

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        answer?.complete(it)
    }

    init {
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            // Например, экран повернули при открытом вопросе: ждать ответа больше некому
            override fun onDestroy(owner: LifecycleOwner) {
                answer?.cancel()
            }
        })
    }

    suspend fun require() {
        val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
        if (activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) return
        val result = CompletableDeferred<Boolean>().also { answer = it }
        launcher.launch(permission)
        if (!result.await()) throw LocalNetworkDeniedException()
    }
}
