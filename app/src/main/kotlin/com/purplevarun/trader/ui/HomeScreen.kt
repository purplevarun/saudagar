package com.purplevarun.trader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import com.purplevarun.trader.R
import com.purplevarun.trader.engine.GameConstants
import com.purplevarun.trader.engine.GoodId
import com.purplevarun.trader.engine.RunState
import java.util.Locale

/**
 * The home screen is the mandi: your standing on top, one row per good in the middle, and at
 * the bottom the places every city has, then Travel — which opens the rail map — and End day,
 * which is the other way a day passes. Trading here all day is free; waiting is what costs.
 *
 * The goods list is the only part that scrolls, so the buttons and the places can never be
 * pushed off screen.
 */
@Composable
fun HomeScreen(
    state: RunState,
    onBuy: (GoodId) -> Unit,
    onSell: (GoodId) -> Unit,
    onExact: (GoodId) -> Unit,
    onOpenPlace: (Overlay) -> Unit,
    onTravel: () -> Unit,
    onEndDay: () -> Unit,
    onEndRun: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(UiColors.Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag(TestTags.MARKET),
    ) {
        val placesMaxHeight = maxHeight * UiDimens.PLACES_HEIGHT_FRACTION
        Column(Modifier.fillMaxSize()) {
            // Everything above the footer scrolls, so the places and the two ways out of
            // the day stay pinned and can never be pushed off screen.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Header(state, onEndRun)
                MandiHeader(state)
                Divider()
                for (good in GameConstants.GOODS) {
                    MarketRow(state, good, onBuy, onSell, onExact)
                    Divider()
                }
            }
            Footer(state, onOpenPlace, onTravel, onEndDay, placesMaxHeight)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(state: RunState, onEndRun: () -> Unit) {
    val today = dateText(state.day)

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = UiDimens.ScreenPadding)
            .padding(top = UiDimens.HeaderPaddingTop, bottom = UiDimens.HeaderPaddingBottom),
    ) {
        BasicText(
            text = stringResource(R.string.net_worth_label, today).uppercase(Locale.ROOT),
            style = UiType.Overline,
        )
        BasicText(
            text = formatRupees(state.netWorthRupees),
            modifier = Modifier.fillMaxWidth().testTag(TestTags.NET_WORTH),
            style = UiType.NetWorth,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(
                minFontSize = UiType.NetWorthMinSize,
                maxFontSize = UiType.NetWorthMaxSize,
                stepSize = UiType.NetWorthSizeStep,
            ),
        )
        Spacer(Modifier.height(UiDimens.HeaderProgressGapBottom))
        // Sits on one line when there is room and wraps when there is not.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(UiDimens.HeaderLineGap),
        ) {
            Column(Modifier.align(Alignment.CenterVertically)) {
                BasicText(
                    text = stringResource(R.string.day_plain, state.day),
                    style = UiType.Body,
                )
                BasicText(
                    text = stringResource(R.string.lives_on, formatRupees(state.livingCostPerDay)),
                    style = UiType.Small,
                )
            }
            BasicText(
                text = stringResource(
                    R.string.cash_and_debt,
                    formatRupees(state.cashRupees),
                    formatRupees(state.debtRupees),
                ),
                style = UiType.Body,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
            TextButton(
                text = stringResource(R.string.end_the_run),
                onClick = onEndRun,
                modifier = Modifier.testTag(TestTags.END_RUN),
            )
        }
    }
}

/**
 * The strip pinned to the bottom of the mandi: the places every city has — the sahukar, the
 * bank, the luggage shop, the godown — each a chip that opens its own sheet, and under them
 * the two ways out of the day: Travel, which opens the map, and End day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Footer(
    state: RunState,
    onOpenPlace: (Overlay) -> Unit,
    onTravel: () -> Unit,
    onEndDay: () -> Unit,
    placesMaxHeight: Dp,
) {
    val shape = RoundedCornerShape(topStart = UiDimens.DrawerCorner, topEnd = UiDimens.DrawerCorner)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(UiColors.Panel)
            .border(UiDimens.DrawerBorder, UiColors.Line, shape)
            .padding(horizontal = UiDimens.ScreenPadding)
            .padding(top = UiDimens.DrawerPaddingTop, bottom = UiDimens.DrawerPaddingBottom),
    ) {
        // Capped and scrolled inside, so a big text size can never push the footer off screen.
        FlowRow(
            Modifier
                .fillMaxWidth()
                .heightIn(max = placesMaxHeight)
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(UiDimens.ChipGap),
            verticalArrangement = Arrangement.spacedBy(UiDimens.ChipGap),
        ) {
            PlaceChip(
                name = stringResource(R.string.place_sahukar),
                status = if (state.debtRupees > 0) {
                    if (state.debtDueDay > 0) {
                        stringResource(
                            R.string.owe_amount_due,
                            formatRupees(state.debtRupees),
                            state.debtDueDay,
                        )
                    } else {
                        stringResource(R.string.owe_amount, formatRupees(state.debtRupees))
                    }
                } else {
                    stringResource(R.string.no_debt)
                },
                testTag = TestTags.PLACE_SAHUKAR,
                onClick = { onOpenPlace(Overlay.Sahukar) },
            )
            PlaceChip(
                name = stringResource(R.string.place_bank),
                status = if (state.bankRupees > 0) {
                    stringResource(R.string.saved_amount, formatRupees(state.bankRupees))
                } else {
                    stringResource(R.string.nothing_saved)
                },
                testTag = TestTags.PLACE_BANK,
                onClick = { onOpenPlace(Overlay.Bank) },
            )
            PlaceChip(
                name = stringResource(R.string.place_luggage),
                status = stringResource(
                    R.string.transport_and_capacity,
                    stringResource(transportNameRes(state.transport)),
                    state.luggageCapacity,
                ),
                testTag = TestTags.PLACE_LUGGAGE,
                onClick = { onOpenPlace(Overlay.Luggage) },
            )
            PlaceChip(
                name = stringResource(R.string.place_godown),
                status = if (state.godownUsed(state.city) > 0) {
                    stringResource(
                        R.string.godown_stored,
                        state.godownUsed(state.city),
                        GameConstants.GODOWN_DAILY_RENT_RUPEES,
                    )
                } else {
                    stringResource(R.string.godown_nothing)
                },
                testTag = TestTags.PLACE_GODOWN,
                onClick = { onOpenPlace(Overlay.Godown) },
            )
        }
        Spacer(Modifier.height(UiDimens.SheetActionsGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiDimens.ChipGap)) {
            SecondaryButton(
                text = stringResource(R.string.travel),
                onClick = onTravel,
                modifier = Modifier.weight(1f).testTag(TestTags.TRAVEL),
            )
            PrimaryButton(
                text = stringResource(R.string.end_day),
                enabled = true,
                onClick = onEndDay,
                modifier = Modifier.weight(1f).testTag(TestTags.END_DAY),
            )
        }
    }
}

/** One place in the footer: its name and how you stand with it, small enough to sit in a row. */
@Composable
private fun PlaceChip(name: String, status: String, testTag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(UiDimens.ButtonCorner)
    Column(
        Modifier
            .heightIn(min = UiDimens.MinTouchTarget)
            .clip(shape)
            .background(UiColors.Paper)
            .border(UiDimens.ChipBorder, UiColors.Line, shape)
            .clickable(role = Role.Button, onClickLabel = name, onClick = onClick)
            .padding(
                horizontal = UiDimens.ChipPaddingHorizontal,
                vertical = UiDimens.ChipPaddingVertical,
            )
            .testTag(testTag),
    ) {
        BasicText(name, style = UiType.PlaceName)
        Spacer(Modifier.height(UiDimens.PlaceChipLineGap))
        BasicText(status, style = UiType.Small)
    }
}
