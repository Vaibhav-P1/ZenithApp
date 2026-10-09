package com.example.zenith.testutil

import com.example.zenith.domain.time.CurrentDate
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A calendar the test turns by hand. */
class FakeCurrentDate(initial: LocalDate = LocalDate.now()) : CurrentDate {
    private val state = MutableStateFlow(initial)
    override val today: Flow<LocalDate> = state
    override fun now(): LocalDate = state.value
    fun set(date: LocalDate) { state.value = date }
}
