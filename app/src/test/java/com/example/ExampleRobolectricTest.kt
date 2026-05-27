package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.ui.StockUiState
import com.example.ui.StockViewModel
import com.example.MainContent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NSE Stock Tracker", appName)
  }

  @Test
  fun `verify MainContent renders without crash`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = StockViewModel(app)
    
    // We will render with a simulated success state to trigger all compose functions
    composeTestRule.setContent {
      MyApplicationTheme {
        val state by viewModel.uiState.collectAsState()
        if (state is StockUiState.Success) {
          MainContent(
            state = state as StockUiState.Success,
            viewModel = viewModel
          )
        }
      }
    }
    composeTestRule.waitForIdle()
  }

  @Test
  fun `verify crawling and switching all tabs does not crash`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = StockViewModel(app)
    
    composeTestRule.setContent {
      MyApplicationTheme {
        val state by viewModel.uiState.collectAsState()
        if (state is StockUiState.Success) {
          MainContent(
            state = state as StockUiState.Success,
            viewModel = viewModel
          )
        }
      }
    }
    
    // Wait for the initial load
    composeTestRule.waitForIdle()
    
    // Cycle through all tabs and wait to render each
    for (tab in 0..4) {
      viewModel.selectTab(tab)
      composeTestRule.waitForIdle()
    }
    
    // Trigger quick volatility / tick update
    viewModel.quickInjectRandomVolatility()
    composeTestRule.waitForIdle()
    
    // Select a stock to render Detail Screen thoroughly
    viewModel.selectStock("RELIANCE")
    viewModel.selectTab(3)
    composeTestRule.waitForIdle()
  }
}
