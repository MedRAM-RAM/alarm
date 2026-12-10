package com.example.ui

import com.example.data.local.AlarmEntity

/**
 * The selected visibility mode for the alarm list.
 */
enum class AlarmListFilter {
    ALL,
    ENABLED,
    DISABLED
}

/**
 * Returns only alarms matching the selected enabled state.
 * The original list is returned for [AlarmListFilter.ALL].
 */
fun List<AlarmEntity>.filteredBy(filter: AlarmListFilter): List<AlarmEntity> =
    when (filter) {
        AlarmListFilter.ALL -> this
        AlarmListFilter.ENABLED -> filter { it.isEnabled }
        AlarmListFilter.DISABLED -> filter { !it.isEnabled }
    }
