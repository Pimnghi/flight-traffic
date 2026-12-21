package com.flight.traffic.feature.transfer

import androidx.compose.runtime.Composable
import com.flight.traffic.domain.repository.TransitPlan

import com.flight.traffic.data.repository.SearchCatalog

@Composable
internal fun OnlineTransfer(catalog: SearchCatalog, onBack: () -> Unit, onMap: (TransitPlan) -> Unit) = Unit

@Composable
internal fun TransferMap(plan: TransitPlan, close: () -> Unit) = Unit
