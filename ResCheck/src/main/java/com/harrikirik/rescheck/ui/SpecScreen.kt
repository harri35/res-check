package com.harrikirik.rescheck.ui

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.InfoCategory
import com.harrikirik.rescheck.dto.InfoDensityItem
import com.harrikirik.rescheck.dto.InfoImageItem
import com.harrikirik.rescheck.dto.InfoItem
import com.harrikirik.rescheck.ui.theme.Accent
import com.harrikirik.rescheck.ui.theme.Accent70
import com.harrikirik.rescheck.ui.theme.DividerLow
import com.harrikirik.rescheck.util.Util
import java.util.Locale

@Suppress("LongMethod")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SpecScreen(viewModel: SpecViewModel) {
    val filteredInfo by viewModel.filteredInfo.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    var isSearchActive by remember { mutableStateOf(false) }
    var isDemoModeActive by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(configuration) {
        viewModel.refreshInfo(context)
    }

    val window = (context as? Activity)?.window
    LaunchedEffect(isDemoModeActive) {
        window?.let { w ->
            val controller = WindowCompat.getInsetsController(w, w.decorView)
            if (isDemoModeActive) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            placeholder = { Text(stringResource(R.string.text_filter_hint)) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                            ),
                            trailingIcon = {
                                IconButton(onClick = {
                                    viewModel.onSearchQueryChanged("")
                                    isSearchActive = false
                                }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_close_search)
                                    )
                                }
                            },
                            singleLine = true
                        )
                    } else {
                        Text(stringResource(R.string.app_name))
                    }
                },
                actions = {
                    if (!isSearchActive) {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.cd_search)
                            )
                        }
                    }
                    IconButton(onClick = {
                        Util.copyToClipboard(context, viewModel.getFullInfoString(context), true)
                    }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_to_clipboard)
                        )
                    }
                    IconButton(onClick = {
                        Util.shareText(context, context.getString(R.string.title_share_with), viewModel.getFullInfoString(context))
                    }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.cd_share)
                        )
                    }
                    IconButton(onClick = { isDemoModeActive = true }) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.cd_demo_mode)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        Content(paddingValues, filteredInfo)
    }

    if (isDemoModeActive) {
        DemoModeOverlay(specs = filteredInfo, onDismiss = { isDemoModeActive = false })
    }
}

@Composable
private fun Content(
    paddingValues: PaddingValues,
    filteredInfo: List<BaseInfoObject>
) {
    Box(modifier = Modifier.padding(paddingValues)) {
        if (filteredInfo.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.text_nothing_found),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filteredInfo) { item ->
                    when (item) {
                        is InfoCategory -> CategoryHeader(item)
                        is InfoDensityItem -> SpecDensityItem(item)
                        is InfoItem -> SpecItem(item)
                        is InfoImageItem -> SpecImageItem(item)
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryHeader(category: InfoCategory) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondary)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = category.name.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.titleLarge,
            color = Accent
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpecItem(item: InfoItem) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { Util.copyToClipboard(context, item.toPrintableString(), true) },
                onLongClick = { Util.shareText(context, context.getString(R.string.title_share_with), item.toPrintableString() ?: "") }
            )
            .padding(16.dp)
    ) {
        Text(
            text = item.key.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelMedium,
            color = Accent70
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.value ?: "",
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            ),
            color = Accent
        )
    }
    HorizontalDivider(color = DividerLow)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpecDensityItem(item: InfoDensityItem) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { Util.copyToClipboard(context, item.toPrintableString(), true) },
                onLongClick = { Util.shareText(context, context.getString(R.string.title_share_with), item.toPrintableString()) }
            )
            .padding(16.dp)
    ) {
        Text(
            text = item.key.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelMedium,
            color = Accent70
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = Color.Transparent,
                modifier = Modifier.border(1.dp, Accent, RoundedCornerShape(4.dp))
            ) {
                Text(
                    text = item.bucketName,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = Accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "${item.densityDpi} DPI",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = Accent
            )
        }
    }
    HorizontalDivider(color = DividerLow)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpecImageItem(item: InfoImageItem) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { Util.copyToClipboard(context, item.toPrintableString(), true) },
                onLongClick = { Util.shareText(context, context.getString(R.string.title_share_with), item.toPrintableString() ?: "") }
            )
            .padding(16.dp)
    ) {
        Text(
            text = item.key.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelMedium,
            color = Accent70
        )
        Spacer(modifier = Modifier.height(4.dp))
        Image(
            painter = painterResource(id = item.drawableId),
            contentDescription = null,
            modifier = Modifier.size(35.dp),
            colorFilter = ColorFilter.tint(Accent)
        )
    }
    HorizontalDivider(color = DividerLow)
}
