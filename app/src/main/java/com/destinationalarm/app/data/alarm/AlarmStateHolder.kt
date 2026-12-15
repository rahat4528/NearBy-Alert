package com.destinationalarm.app.data.alarm

import com.destinationalarm.app.domain.alarm.AlarmRuntimeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmStateHolder
    @Inject
    constructor() {
        private val _state = MutableStateFlow(AlarmRuntimeState())
        val state: StateFlow<AlarmRuntimeState> = _state.asStateFlow()

        fun update(transform: (AlarmRuntimeState) -> AlarmRuntimeState) {
            _state.update(transform)
        }

        fun reset() {
            _state.value = AlarmRuntimeState()
        }
    }
