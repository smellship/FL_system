package com.example.fl_system

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlin.system.exitProcess

@OptIn(ExperimentalMaterial3Api::class)
class ErrorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val errorInfo = intent.getStringExtra("ERROR_INFO") ?: "未知错误"

        setContent {
            Scaffold(
                topBar = { TopAppBar(title = { Text("应用发生错误") }) }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .padding(padding)
                        .padding(16.dp)
                        .fillMaxSize()
                ) {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        item {
                            Text(
                                text = errorInfo,
                                color = Color.Red,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Button(
                        onClick = { exitProcess(0) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("关闭应用")
                    }
                }
            }
        }
    }
}