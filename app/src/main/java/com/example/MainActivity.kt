package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.TensorTuneApp
import com.example.viewmodel.TensorTuneViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: TensorTuneViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TensorTuneApp(viewModel = viewModel)
        }
    }
}
