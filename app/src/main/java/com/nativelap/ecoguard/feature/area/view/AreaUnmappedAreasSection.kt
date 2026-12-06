package com.nativelap.ecoguard.feature.area.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.feature.area.viewmodel.UnmappedAreasUiState
import com.nativelap.ecoguard.ui.component.InfoRow
import com.nativelap.ecoguard.ui.component.InfoTableBox
import com.nativelap.ecoguard.ui.component.InlineEmptyState
import com.nativelap.ecoguard.ui.theme.AppSpacing

@Composable
fun AreaUnmappedAreasSection(
    state: UnmappedAreasUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = AppSpacing.screenHorizontal, vertical = AppSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.area_unmapped_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        when (state) {
            UnmappedAreasUiState.Loading -> {
                CircularProgressIndicator()
            }

            UnmappedAreasUiState.LoadFailed -> {
                InlineEmptyState(
                    iconRes = R.drawable.ic_map_30,
                    title = stringResource(R.string.area_unmapped_load_failed),
                    description = stringResource(R.string.area_load_failed_description),
                    actionText = stringResource(R.string.action_retry),
                    onActionClick = onRetry,
                )
            }

            is UnmappedAreasUiState.Content -> {
                if (state.areas.isEmpty()) {
                    Text(
                        text = stringResource(R.string.area_unmapped_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    InfoTableBox {
                        state.areas.forEach { area ->
                            InfoRow(label = area.name, value = area.zoneCode)
                        }
                    }
                }
            }
        }
    }
}
