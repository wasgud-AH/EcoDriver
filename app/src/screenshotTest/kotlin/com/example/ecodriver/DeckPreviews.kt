package com.example.ecodriver

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.example.ecodriver.ui.screens.GasStationsPreview
import com.example.ecodriver.ui.screens.GlanceDashboardPreview
import com.example.ecodriver.ui.screens.LiveDataPreview
import com.example.ecodriver.ui.screens.StatisticsPreview
import com.example.ecodriver.ui.screens.TripReportPreview

// Renders the screens' Android Studio previews to PNG for the project slides.
@PreviewTest @Preview(widthDp = 390, heightDp = 844) @Composable
fun Dashboard() = GlanceDashboardPreview()

@PreviewTest @Preview(widthDp = 390, heightDp = 900) @Composable
fun LiveData() = LiveDataPreview()

@PreviewTest @Preview(widthDp = 390, heightDp = 1100) @Composable
fun TripReport() = TripReportPreview()

@PreviewTest @Preview(widthDp = 390, heightDp = 1000) @Composable
fun Statistics() = StatisticsPreview()

@PreviewTest @Preview(widthDp = 390, heightDp = 844) @Composable
fun FindGas() = GasStationsPreview()
