package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.CurrencyStrengthAndFlowCard
import com.example.ui.viewmodel.CurrencyStrengthState
import com.example.ui.viewmodel.SignalEngineViewModel

@Composable
fun CurrencyStrengthScreen(
    viewModel: SignalEngineViewModel,
    onNavigateToSignalEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currencyStrengthState by viewModel.currencyStrengthState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (currencyStrengthState is CurrencyStrengthState.Idle ||
            currencyStrengthState is CurrencyStrengthState.Error
        ) {
            viewModel.loadCurrencyStrength()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("currency_strength_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CurrencyStrengthAndFlowCard(
                    state = currencyStrengthState,
                    onRefresh = viewModel::loadCurrencyStrength,
                    onSelectPair = { symbol ->
                        viewModel.selectPairBySymbol(symbol)
                        onNavigateToSignalEngine()
                    }
                )
            }
        }
    }
}
