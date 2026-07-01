package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.data.database.AppDatabase
import com.example.data.repository.ConversionRepository
import com.example.ui.ConversionDashboard
import com.example.ui.ConversionViewModel
import com.example.ui.ConversionViewModelFactory
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize Room DB, repository and view model
        val database = AppDatabase.getDatabase(applicationContext)
        val repository = ConversionRepository(database.conversionHistoryDao())
        val viewModel: ConversionViewModel by viewModels {
            ConversionViewModelFactory(repository)
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ConversionDashboard(viewModel)
                }
            }
        }
    }
}
