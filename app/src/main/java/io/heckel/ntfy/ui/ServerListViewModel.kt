package io.heckel.ntfy.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.heckel.ntfy.db.ConnectionState
import io.heckel.ntfy.db.Repository
import io.heckel.ntfy.db.Server
import io.heckel.ntfy.db.Subscription
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ServerListViewModel(private val repository: Repository) : ViewModel() {

    val servers: LiveData<List<ServerWithStatus>> by lazy {
        val result = MediatorLiveData<List<ServerWithStatus>>()
        var cachedServers: List<Server> = emptyList()
        var cachedSubscriptions: List<Subscription> = emptyList()

        fun recompute() {
            val subscriptionsByBaseUrl = cachedSubscriptions.groupBy { it.baseUrl }
            result.value = cachedServers.map { server ->
                val subs = subscriptionsByBaseUrl[server.baseUrl].orEmpty()
                val newCount = subs.sumOf { it.newCount }
                val state = when {
                    subs.any { it.connectionDetails.state == ConnectionState.CONNECTED } -> ConnectionState.CONNECTED
                    subs.any { it.connectionDetails.state == ConnectionState.CONNECTING } -> ConnectionState.CONNECTING
                    else -> ConnectionState.NOT_APPLICABLE
                }
                ServerWithStatus(server, newCount, state)
            }
        }

        result.addSource(repository.getServersLiveData()) { servers ->
            cachedServers = servers ?: emptyList()
            recompute()
        }
        result.addSource(repository.getSubscriptionsLiveData()) { subs ->
            cachedSubscriptions = subs ?: emptyList()
            recompute()
        }
        result
    }

    fun addServer(server: Server) = viewModelScope.launch(Dispatchers.IO) {
        repository.addServer(server)
    }

    fun updateServer(server: Server) = viewModelScope.launch(Dispatchers.IO) {
        repository.updateServer(server)
    }

    fun removeServer(baseUrl: String) = viewModelScope.launch(Dispatchers.IO) {
        val subscriptions = repository.getSubscriptions().filter { it.baseUrl == baseUrl }
        subscriptions.forEach { repository.removeSubscription(it) }
        repository.removeServer(baseUrl)
    }
}

class ServerListViewModelFactory(private val repository: Repository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        when {
            modelClass.isAssignableFrom(ServerListViewModel::class.java) -> ServerListViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown viewModel class $modelClass")
        }
}
