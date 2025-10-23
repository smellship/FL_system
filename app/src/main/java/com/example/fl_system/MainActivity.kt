package com.example.fl_system

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import com.example.fl_system.data.AppDatabase
import com.example.fl_system.ui.CalendarScreen
import com.example.fl_system.ui.DetailScreen
import com.example.fl_system.viewmodel.MainViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
        }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private val db by lazy {
        Room.databaseBuilder(applicationContext, AppDatabase::class.java, "app.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    private val viewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return MainViewModel(application, db.dayEntryDao(), db.memoDao(), db.anniversaryDao()) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        askNotificationPermission()

        setContent {
            AppNavigation(viewModel = viewModel)
        }
    }
}

@Composable
fun AppNavigation(viewModel: MainViewModel) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = "calendar") {
        composable(route = "calendar") {
            CalendarScreen(
                viewModel = viewModel,
                onDateSelected = { date ->
                    navController.navigate("detail/${date.toEpochDay()}")
                }
            )
        }
        composable(route = "detail/{date}") { backStackEntry ->
            val dateLong = backStackEntry.arguments?.getString("date")?.toLongOrNull() ?: return@composable
            val selectedDate = LocalDate.ofEpochDay(dateLong)
            DetailScreen(
                date = selectedDate,
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}