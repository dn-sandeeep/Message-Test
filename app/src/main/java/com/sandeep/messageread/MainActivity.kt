package com.sandeep.messageread

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.sandeep.messageread.presentation.HomeScreen
import com.sandeep.messageread.presentation.HomeViewModel
import com.sandeep.messageread.presentation.PermissionScreen
import com.sandeep.messageread.ui.theme.MessageReadTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MessageReadTheme {
                val viewModel: HomeViewModel = hiltViewModel()
                val transactions by viewModel.transactions.collectAsState()
                val totalCredit by viewModel.totalCredit.collectAsState()
                val totalDebit by viewModel.totalDebit.collectAsState()
                val permissionGranted by viewModel.permissionGranted.collectAsState()

                // Check permission on launch
                LaunchedEffect(Unit) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.RECEIVE_SMS
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.onPermissionResult(granted)
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    val allGranted = permissions.values.all { it }
                    viewModel.onPermissionResult(allGranted)
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    if (permissionGranted) {
                        HomeScreen(
                            transactions = transactions,
                            totalCredit = totalCredit,
                            totalDebit = totalDebit,
                            onDeleteTransaction = viewModel::deleteTransaction,
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else {
                        PermissionScreen(
                            onRequestPermission = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.RECEIVE_SMS,
                                        Manifest.permission.READ_SMS
                                    )
                                )
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}