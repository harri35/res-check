package com.harrikirik.rescheck.activity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.TvSpecScreen
import com.harrikirik.rescheck.ui.theme.ResCheckTheme

class TvActivity : ComponentActivity() {
    private val viewModel: SpecViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ResCheckTheme {
                TvSpecScreen(viewModel)
            }
        }
    }
}
