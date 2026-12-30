package com.harrikirik.rescheck.wear.navigation

import androidx.navigation3.runtime.NavKey
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.VisualToolType
import kotlinx.serialization.Serializable

@Serializable
data object WearHomeRoute : NavKey

@Serializable
data class WearSpecListRoute(val category: SpecCategoryType) : NavKey

@Serializable
data class WearSpecDetailRoute(val specId: String) : NavKey

@Serializable
data object WearHighlightsRoute : NavKey

@Serializable
data class WearVisualToolRoute(val tool: VisualToolType) : NavKey
