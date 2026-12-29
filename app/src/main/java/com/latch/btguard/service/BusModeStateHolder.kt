package com.latch.btguard.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BusModeRuntimeState(
    val isArmed: Boolean = false,
    val remainingSec: Int = 45,
    val totalSec: Int = 45,
    val targetName: String? = null,
    val targetMac: String? = null,
    val targetConnected: Boolean = false,
    val targetBatteryPct: Int? = null,
    val targetCodec: String? = null,
    val lastLatchMs: Long? = null,
    val statusText: String = "READY FOR BUS"
)

data class IntruderBannerState(
    val title: String,
    val description: String,
    val deviceName: String,
    val macAddress: String,
    val showActions: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

object BusModeStateHolder {
    private val _busState = MutableStateFlow(BusModeRuntimeState())
    val busState: StateFlow<BusModeRuntimeState> = _busState.asStateFlow()

    private val _intruderBanner = MutableStateFlow<IntruderBannerState?>(null)
    val intruderBanner: StateFlow<IntruderBannerState?> = _intruderBanner.asStateFlow()

    fun updateBusState(transform: (BusModeRuntimeState) -> BusModeRuntimeState) {
        _busState.value = transform(_busState.value)
    }

    fun showBanner(banner: IntruderBannerState) {
        _intruderBanner.value = banner
    }

    fun dismissBanner() {
        _intruderBanner.value = null
    }
}
