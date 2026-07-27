package com.harrikirik.rescheck.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.InfoImageItem
import com.harrikirik.rescheck.dto.InfoItem
import com.harrikirik.rescheck.util.InfoUtil
import com.harrikirik.rescheck.util.Util
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class SpecViewModel(application: Application) : AndroidViewModel(application) {

    private val fullInfo = MutableStateFlow<List<BaseInfoObject>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    val filteredInfo: StateFlow<List<BaseInfoObject>> = combine(fullInfo, _searchQuery) { info, query ->
        if (query.isEmpty()) {
            info
        } else {
            info.filter { item ->
                when (item) {
                    is InfoItem -> Util.containsIgnoreCase(query, item.key) || Util.containsIgnoreCase(query, item.value)
                    is InfoImageItem -> Util.containsIgnoreCase(query, item.key)
                    else -> false
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        refreshInfo()
    }

    fun refreshInfo(context: android.content.Context = getApplication()) {
        fullInfo.value = InfoUtil.getFullInfo(context)
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun getFullInfoString(context: android.content.Context = getApplication()): String = InfoUtil.getFullInfoString(context)
}
