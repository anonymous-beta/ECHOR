
package com.anonymousbeta.echor.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymousbeta.echor.data.ChatRepository
import com.anonymousbeta.echor.data.StoredChatMessage
import com.anonymousbeta.echor.data.ChatRepositoryListener
import com.anonymousbeta.echor.network.PeerMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatUiState(
    val fingerprint: String = "",
    val messages: List<StoredChatMessage> = emptyList(),
    val sending: Boolean = false,
    val error: String? = null
)

class ChatViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())

    val uiState: StateFlow<ChatUiState> =
        _uiState.asStateFlow()

    private var activeFingerprint: String? = null

    private val listener = object : ChatRepositoryListener {

        override fun onNewMessage(message: PeerMessage) {
            if (message.peerFingerprint == activeFingerprint) {
                refresh()
            }
        }

        override fun onPeerUpdated(fingerprint: String) = Unit

        override fun onConversationDeleted(fingerprint: String) {
            if (fingerprint == activeFingerprint) {
                refresh()
            }
        }

        override fun onStorageError(error: String) {
            _uiState.value = _uiState.value.copy(error = error)
        }
    }

    init {
        ChatRepository.addListener(listener)
    }

    fun openConversation(fingerprint: String) {

        require(fingerprint.matches(Regex("^[a-fA-F0-9]{64}$")))

        activeFingerprint = fingerprint

        _uiState.value = ChatUiState(
            fingerprint = fingerprint
        )

        refresh()
    }

    fun refresh() {

        val fingerprint = activeFingerprint ?: return

        viewModelScope.launch {

            try {

                val messages = withContext(Dispatchers.IO) {
                    ChatRepository.getConversation(
                        fingerprint,
                        500
                    )
                }

                _uiState.value = _uiState.value.copy(
                    messages = messages,
                    error = null
                )

            } catch (e: Exception) {

                _uiState.value = _uiState.value.copy(
                    error = e.message ?: "Unable to load conversation."
                )
            }
        }
    }

    fun sendMessage(content: String) {

        val fingerprint = activeFingerprint ?: return
        val message = content.trim()

        if (message.isEmpty()) return

        if (message.length > 100_000) {
            _uiState.value = _uiState.value.copy(
                error = "Message exceeds the permitted length."
            )
            return
        }

        if (_uiState.value.sending) return

        viewModelScope.launch {

            _uiState.value = _uiState.value.copy(
                sending = true,
                error = null
            )

            try {

                withContext(Dispatchers.IO) {
                    ChatRepository.sendMessage(
                        fingerprint,
                        message
                    )
                }

                refresh()

            } catch (e: Exception) {

                _uiState.value = _uiState.value.copy(
                    error = e.message ?: "Message transmission failed."
                )

            } finally {

                _uiState.value = _uiState.value.copy(
                    sending = false
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    override fun onCleared() {
        ChatRepository.removeListener(listener)
        super.onCleared()
    }
}
