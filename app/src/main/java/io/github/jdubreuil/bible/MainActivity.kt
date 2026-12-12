package io.github.jdubreuil.bible

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jdubreuil.bible.ui.AppRoot
import io.github.jdubreuil.bible.ui.BibleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BibleTheme {
                val viewModel: BibleViewModel = viewModel()
                AppRoot(viewModel)
            }
        }
    }
}
