package com.harrikirik.rescheck.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object SpecListRoute : NavKey

@Serializable
data class SpecDetailRoute(val specId: String) : NavKey

@Serializable
data object DeviceOverviewRoute : NavKey
