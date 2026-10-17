package com.example.zenith.domain.timer

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// What the user should be told about a finished session.
sealed class SessionEvent {
    data class TooShort(val seconds: Int) : SessionEvent()
    data class Saved(val seconds: Int, val clientSessionId: String) : SessionEvent()
    data class Interrupted(val seconds: Int, val reason: InterruptReason) : SessionEvent()
}

// Process-wide channel between the timer service / recovery code and whatever UI is showing.
@Singleton
class SessionEvents @Inject constructor() {
    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<SessionEvent> = _events.asSharedFlow()

    fun emit(event: SessionEvent) {
        _events.tryEmit(event)
    }
}
