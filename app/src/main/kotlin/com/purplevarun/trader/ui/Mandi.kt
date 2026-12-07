package com.purplevarun.trader.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import com.purplevarun.trader.R
import com.purplevarun.trader.engine.Action
import com.purplevarun.trader.engine.Game
import com.purplevarun.trader.engine.GameConstants
import com.purplevarun.trader.engine.Good
import com.purplevarun.trader.engine.GoodId
import com.purplevarun.trader.engine.Market
import com.purplevarun.trader.engine.RunState
import kotlin.math.max

/** The mandi's header: the city's name, its speciality, and today's biggest movers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MandiHeader(state: RunState, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = UiDimens.ScreenPadding)
            .padding(top = UiDimens.BarPaddingTop, bottom = UiDimens.BarPaddingBottom),
        verticalArrangement = Arrangement.spacedBy(UiDimens.BarLineGap),
    ) {
        BasicText(
            text = stringResource(R.string.market_title, stringResource(cityNameRes(state.city))),
            style = UiType.Title,
        )
        val speciality = GameConstants.specialityOf(state.city)
        if (speciality != null) {
            BasicText(
                text = stringResource(
                    R.string.market_speciality,
                    stringResource(goodNameRes(speciality)).lowercase(),
                ),
                style = UiType.Small,
            )
        }
        val movers = state.movers().take(MOVERS_SHOWN)
        if (movers.isNotEmpty()) {
            BasicText(
                moversLine(movers),
                style = UiType.Small,
                modifier = Modifier.testTag(TestTags.MARKET_MOVERS),
            )
        }
        val tip = Market.tipOfDay(state.seed, state.day)
        if (tip.percent != 0) {
            BasicText(
                text = stringResource(
                    if (tip.percent > 0) R.string.mandi_word_up else R.string.mandi_word_down,
                    stringResource(goodNameRes(tip.good)).lowercase(),
                    stringResource(cityNameRes(tip.city)).lowercase(),
                ),
                style = UiType.Small,
                modifier = Modifier.testTag(TestTags.MANDI_WORD),
            )
        }
    }
}

/** One good in the mandi: its name and how many you hold, against its price and − / all / +. */
@Composable
fun MarketRow(
    state: RunState,
    good: Good,
    onAction: (Action) -> Unit,
) {
    val name = stringResource(goodNameRes(good.id))
    val unit = stringResource(unitNameRes(good.unit))
    val held = state.held(good.id)
    val maxBuyable = state.maxBuyable(good.id)
    val canBuy = Game.check(state, Action.Buy(good.id, 1)) == null
    val canSell = held > 0

    InfoBesideOrAboveTrade(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = UiDimens.RowMinHeight)
            .padding(horizontal = UiDimens.ScreenPadding, vertical = UiDimens.RowPaddingVertical),
        info = {
            Column {
                BasicText(name, style = UiType.GoodName)
                BasicText(
                    text = if (held > 0) {
                        stringResource(R.string.held_some, unit, held)
                    } else {
                        stringResource(R.string.held_none, unit)
                    },
                    style = UiType.Small,
                )
            }
        },
        trade = {
            Column(horizontalAlignment = Alignment.End) {
                BasicText(formatRupees(state.priceOf(good.id)), style = UiType.Price)
                ChangeText(state.changePercentOf(good.id))
                Spacer(Modifier.height(UiDimens.RowStackGap))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(
                        symbol = "−",
                        label = stringResource(R.string.sell_one, name),
                        filled = false,
                        enabled = canSell,
                        onClick = { onAction(Action.Sell(good.id, 1)) },
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AmountChip(
                            text = stringResource(R.string.sell_all),
                            label = stringResource(R.string.sell_all_label, name),
                            enabled = canSell,
                            onClick = { onAction(Action.Sell(good.id, held)) },
                            modifier = Modifier.testTag(TestTags.sellAll(good.id)),
                        )
                        AmountChip(
                            text = stringResource(R.string.buy_all),
                            label = stringResource(R.string.buy_all_label, name),
                            enabled = maxBuyable > 0,
                            onClick = { onAction(Action.Buy(good.id, maxBuyable)) },
                            modifier = Modifier.testTag(TestTags.buyAll(good.id)),
                        )
                    }
                    RoundButton(
                        symbol = "+",
                        label = stringResource(R.string.buy_one, name),
                        filled = true,
                        enabled = canBuy,
                        onClick = { onAction(Action.Buy(good.id, 1)) },
                    )
                }
            }
        },
    )
}

private const val MOVERS_SHOWN = 3

/** "▲ onions 32% · ▼ cotton 4%" — the mandi's biggest moves since yesterday. */
@Composable
private fun moversLine(movers: List<Pair<GoodId, Int>>): String {
    val separator = stringResource(R.string.list_separator)
    val parts = mutableListOf<String>()
    for ((good, percent) in movers) {
        val name = stringResource(goodNameRes(good)).lowercase()
        parts += stringResource(
            if (percent > 0) R.string.mover_up else R.string.mover_down,
            name,
            kotlin.math.abs(percent),
        )
    }
    return parts.joinToString(separator)
}

@Composable
private fun ChangeText(percent: Int) {
    val (text, color) = when {
        percent > 0 -> stringResource(R.string.change_up, percent) to UiColors.Up
        percent < 0 -> stringResource(R.string.change_down, -percent) to UiColors.Down
        else -> stringResource(R.string.change_flat) to UiColors.Mute
    }
    BasicText(text, style = UiType.Change.copy(color = color))
}

/**
 * Puts the good's name beside its price and buttons when there is room for its longest word,
 * and above them, right-aligned, when there is not (a narrow phone or very large text).
 * Nothing is ever squeezed narrower than a word.
 */
@Composable
private fun InfoBesideOrAboveTrade(
    info: @Composable () -> Unit,
    trade: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(info, trade), modifier = modifier) { (infoMeasurables, tradeMeasurables), constraints ->
        val width = constraints.maxWidth
        val gap = UiDimens.RowGap.roundToPx()
        val tradePlaceable = tradeMeasurables.single().measure(Constraints(maxWidth = width))
        val infoMeasurable = infoMeasurables.single()
        val besideWidth = width - tradePlaceable.width - gap
        val fitsBeside = besideWidth > 0 && infoMeasurable.minIntrinsicWidth(Constraints.Infinity) <= besideWidth

        if (fitsBeside) {
            val infoPlaceable = infoMeasurable.measure(Constraints(maxWidth = besideWidth))
            val height = max(max(infoPlaceable.height, tradePlaceable.height), constraints.minHeight)
            layout(width, height) {
                infoPlaceable.place(0, (height - infoPlaceable.height) / 2)
                tradePlaceable.place(width - tradePlaceable.width, (height - tradePlaceable.height) / 2)
            }
        } else {
            val infoPlaceable = infoMeasurable.measure(Constraints(maxWidth = width))
            val stackGap = UiDimens.RowStackGap.roundToPx()
            val height = max(infoPlaceable.height + stackGap + tradePlaceable.height, constraints.minHeight)
            layout(width, height) {
                infoPlaceable.place(0, 0)
                tradePlaceable.place(width - tradePlaceable.width, infoPlaceable.height + stackGap)
            }
        }
    }
}
