package com.harrikirik.rescheck.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.harrikirik.rescheck.BuildConfig
import com.harrikirik.rescheck.ui.SpecScreen
import com.harrikirik.rescheck.ui.SpecViewModel
import com.harrikirik.rescheck.ui.theme.ResCheckTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SpecViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            ResCheckTheme {
                SpecScreen(viewModel)
            }
        }

        // Support opening TV activity for testing in debug builds
        if (BuildConfig.DEBUG && intent.getBooleanExtra("open_tv", false)) {
            startActivity(Intent(this, TvActivity::class.java))
        }
    }
}
