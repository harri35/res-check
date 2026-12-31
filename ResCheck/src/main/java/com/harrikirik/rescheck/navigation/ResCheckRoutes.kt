package com.harrikirik.rescheck.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object SpecListRoute : NavKey

@Serializable
data class SpecDetailRoute(val specId: String, val focusConverterToken: Int = 0) : NavKey

@Serializable
data object DeviceOverviewRoute : NavKey
