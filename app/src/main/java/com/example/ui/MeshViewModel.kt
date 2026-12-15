package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceTelemetryHelper
import com.example.data.MeshRadioStatus
import com.example.data.MeshRepository
import com.example.data.local.ChatMessageEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.LocalProfileEntity
import com.example.data.local.MeshAttachmentEntity
import com.example.data.local.MeshDatabase
import com.example.data.local.MeshPeerEntity
import com.example.data.local.MeshSettingsEntity
import com.example.data.local.SosAlertEntity
import com.example.mesh.MeshRouterStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MeshAppStartState {
    data object Loading : MeshAppStartState
    data class Ready(val onboardingCompleted: Boolean) : MeshAppStartState
}

class MeshViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MeshDatabase.getInstance(application)
    private val repository = MeshRepository(application, database)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _radioStatus = MutableStateFlow(DeviceTelemetryHelper.readStatus(application))
    val radioStatus: StateFlow<MeshRadioStatus> = _radioStatus.asStateFlow()

    private val _isScanning = MutableStateFlow(true)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _sosStatusMessage = MutableStateFlow<String?>(null)
    val sosStatusMessage: StateFlow<String?> = _sosStatusMessage.asStateFlow()

    val profile: StateFlow<LocalProfileEntity?> = repository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<MeshSettingsEntity> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MeshSettingsEntity())

    val startState: StateFlow<MeshAppStartState> = repository.profile
        .combine(_isScanning) { profileEntity, _ ->
            if (profileEntity == null) {
                MeshAppStartState.Loading
            } else {
                MeshAppStartState.Ready(profileEntity.onboardingCompleted)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MeshAppStartState.Loading)

    val allPeers: StateFlow<List<MeshPeerEntity>> = repository.allPeers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredConversations: StateFlow<List<MeshPeerEntity>> = combine(
        repository.conversations,
        _searchQuery
    ) { list, query ->
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            list
        } else {
            list.filter { peer ->
                peer.name.contains(trimmed, ignoreCase = true) ||
                    peer.id.contains(trimmed, ignoreCase = true) ||
                    peer.lastMessageText.contains(trimmed, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalUnreadCount: StateFlow<Int> = repository.totalUnreadCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val peerCount: StateFlow<Int> = repository.peerCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 6)

    val sosAlerts: StateFlow<List<SosAlertEntity>> = repository.sosAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val outboxCount: StateFlow<Int> = repository.outboxCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val seenCacheCount: StateFlow<Int> = repository.seenCacheCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val attachmentBytes: StateFlow<Long> = repository.attachmentBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val routerStats: StateFlow<MeshRouterStats> = repository.routerStats

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            refreshTelemetry()
        }
    }

    fun refreshTelemetry() {
        val status = DeviceTelemetryHelper.readStatus(getApplication())
        _radioStatus.value = status
        if (_isScanning.value && status.bluetoothPermGranted && status.nearbyWifiPermGranted) {
            viewModelScope.launch {
                repository.setRadioActive(true, peerCount.value)
            }
        }
    }

    fun localFingerprint(): String = repository.getLocalFingerprint()

    fun buildQrPayload(onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(repository.buildIdentityQrPayload())
        }
    }

    fun verifyPeerQr(rawQr: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.verifyPeerQr(rawQr))
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleScanning() {
        val next = !_isScanning.value
        _isScanning.value = next
        viewModelScope.launch {
            val status = DeviceTelemetryHelper.readStatus(getApplication())
            _radioStatus.value = status
            if (!next || (status.bluetoothPermGranted && status.nearbyWifiPermGranted)) {
                repository.setRadioActive(next, peerCount.value)
            }
        }
    }

    fun observePeer(peerId: String): Flow<MeshPeerEntity?> = repository.observePeer(peerId)

    fun observeMessages(peerId: String): Flow<List<ChatMessageEntity>> =
        repository.observeMessages(peerId)

    fun observeAttachments(peerId: String): Flow<List<MeshAttachmentEntity>> =
        repository.observeAttachments(peerId)

    fun observeGroupMembers(groupId: String): Flow<List<GroupMemberEntity>> =
        repository.observeGroupMembers(groupId)

    fun saveProfile(displayName: String, completeOnboarding: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.saveProfile(displayName, completeOnboarding)
            onDone()
        }
    }

    fun skipOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.completeOnboarding()
            onDone()
        }
    }

    fun markConversationRead(peerId: String) {
        viewModelScope.launch {
            repository.markConversationRead(peerId)
        }
    }

    fun sendMessage(peerId: String, text: String) {
        viewModelScope.launch {
            repository.sendMessage(peerId, text)
        }
    }

    fun sendAttachment(peerId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.sendAttachment(peerId, uri) }
        }
    }

    fun createGroup(name: String, memberPeerIds: List<String>, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val groupId = repository.createGroup(name, memberPeerIds)
            onCreated(groupId)
        }
    }

    fun addGroupMember(groupId: String, peerId: String) {
        viewModelScope.launch {
            repository.addGroupMember(groupId, peerId)
        }
    }

    fun removeGroupMemberAndRotateKey(groupId: String, peerId: String) {
        viewModelScope.launch {
            repository.removeGroupMemberAndRotateKey(groupId, peerId)
        }
    }

    fun connectToPeer(peerId: String) {
        viewModelScope.launch {
            repository.connectToPeer(peerId)
        }
    }

    fun togglePeerVerification(peerId: String) {
        viewModelScope.launch {
            repository.togglePeerVerification(peerId)
        }
    }

    fun acknowledgeKeyChange(peerId: String) {
        viewModelScope.launch {
            repository.acknowledgeKeyChange(peerId)
        }
    }

    fun broadcastSos(note: String) {
        viewModelScope.launch {
            refreshTelemetry()
            val result = repository.broadcastSos(
                note = note,
                batteryPercent = _radioStatus.value.batteryPercent
            )
            _sosStatusMessage.value = result.exceptionOrNull()?.message
        }
    }

    fun resolveSosAlert(alert: SosAlertEntity) {
        viewModelScope.launch {
            repository.resolveSosAlert(alert)
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun updateRelayEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.updateRelayEnabled(enabled) }
    }

    fun updateBatteryMode(mode: String) {
        viewModelScope.launch { repository.updateBatteryMode(mode) }
    }

    fun clearRelayCache() {
        viewModelScope.launch { repository.clearRelayCache() }
    }

    fun panicWipe(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.panicWipe()
            _isScanning.value = false
            onComplete()
        }
    }
}
