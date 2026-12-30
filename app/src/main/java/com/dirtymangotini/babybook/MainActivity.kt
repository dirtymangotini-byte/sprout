package com.dirtymangotini.babybook

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.dirtymangotini.babybook.core.design.BabyBookTheme

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels { MainViewModel.factory(application) }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            val locale = LocalConfiguration.current.locales[0]
            val direction = if (isRtlTag(locale.toLanguageTag())) LayoutDirection.Rtl else LayoutDirection.Ltr
            BabyBookTheme {
                val background = MaterialTheme.colorScheme.background
                SideEffect {
                    window.decorView.setBackgroundColor(background.toArgb())
                }
                Surface(modifier = Modifier.fillMaxSize(), color = background) {
                    CompositionLocalProvider(LocalLayoutDirection provides direction) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            BabyBookRoot(viewModel)
                        }
                    }
                }
            }
        }
    }
}
