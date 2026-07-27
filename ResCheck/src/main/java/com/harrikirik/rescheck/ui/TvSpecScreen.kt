package com.harrikirik.rescheck.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.dto.InfoCategory
import com.harrikirik.rescheck.dto.InfoImageItem
import com.harrikirik.rescheck.dto.InfoItem
import com.harrikirik.rescheck.ui.theme.Accent
import com.harrikirik.rescheck.ui.theme.Accent70
import com.harrikirik.rescheck.ui.theme.Background1
import com.harrikirik.rescheck.ui.theme.Background2
import com.harrikirik.rescheck.ui.theme.DividerLow
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSpecScreen(viewModel: SpecViewModel) {
    val infoItems by viewModel.filteredInfo.collectAsState()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    LaunchedEffect(configuration) {
        viewModel.refreshInfo(context)
    }

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Background1)
                .padding(horizontal = 48.dp, vertical = 27.dp)
        ) {
            if (infoItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.text_nothing_found),
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedPadding(8.dp)
                ) {
                    items(infoItems) { item ->
                        when (item) {
                            is InfoCategory -> TvCategoryHeader(item)
                            is InfoItem -> TvSpecItem(item)
                            is InfoImageItem -> TvSpecImageItem(item)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvCategoryHeader(category: InfoCategory) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = SurfaceDefaults.colors(
            containerColor = Background2,
            contentColor = Accent
        )
    ) {
        Text(
            text = category.name.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp),
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSpecItem(item: InfoItem) {
    Surface(
        onClick = { /* Could add copy/share if remote supports it, but usually not on TV */ },
        modifier = Modifier.fillMaxWidth(),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = DividerLow,
            contentColor = Accent,
            focusedContentColor = Accent
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                    fontSize = 24.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSpecImageItem(item: InfoImageItem) {
    Surface(
        onClick = { },
        modifier = Modifier.fillMaxWidth(),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = DividerLow,
            contentColor = Accent,
            focusedContentColor = Accent
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = item.key.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelMedium,
                color = Accent70
            )
            Spacer(modifier = Modifier.height(4.dp))
            Image(
                painter = painterResource(id = item.drawableId),
                contentDescription = item.key,
                modifier = Modifier.size(48.dp),
                colorFilter = ColorFilter.tint(Accent)
            )
        }
    }
}

private fun Arrangement.spacedPadding(dp: androidx.compose.ui.unit.Dp) = Arrangement.spacedBy(dp)
