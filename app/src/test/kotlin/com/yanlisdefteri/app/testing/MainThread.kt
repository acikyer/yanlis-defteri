package com.yanlisdefteri.app.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.ExternalResource
import java.util.concurrent.Executors

/** Room sonuçları başka iş parçacığından döner; ViewModel'ler uygulamadaki gibi tek ana iş parçacığında koşar. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThread : ExternalResource() {
    private lateinit var dispatcher: ExecutorCoroutineDispatcher
    private val models = mutableListOf<ViewModel>()

    override fun before() {
        dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    override fun after() {
        runBlocking {
            models.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
        }
        Dispatchers.resetMain()
        dispatcher.close()
    }

    fun <T> run(block: () -> T): T = runBlocking(dispatcher) { block() }

    fun <T : ViewModel> create(block: () -> T): T = run(block).also { models.add(it) }
}
