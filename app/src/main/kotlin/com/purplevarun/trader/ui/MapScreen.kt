package com.purplevarun.trader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.purplevarun.trader.R
import com.purplevarun.trader.engine.CityId
import com.purplevarun.trader.engine.RunState

/** The rail map, full-screen behind Travel: tap a city to ride to it, tap yours to go back. */
@Composable
fun MapScreen(
    state: RunState,
    onCityTap: (CityId) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    route: List<CityId> = emptyList(),
) {
    Column(
        modifier
            .fillMaxSize()
            .background(UiColors.Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = UiDimens.ScreenPadding)
                .padding(top = UiDimens.BarPaddingTop, bottom = UiDimens.BarPaddingBottom),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(text = stringResource(R.string.map_title), style = UiType.Title)
            TextButton(
                text = stringResource(R.string.done),
                onClick = onDone,
                modifier = Modifier.testTag(TestTags.MAP_DONE),
            )
        }
        RailMap(
            state.city,
            onCityTap,
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            route,
        )
    }
}
