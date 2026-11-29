package com.purplevarun.trader.engine

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Thousands of random moves, checking after every one that no rule of a run has been broken. */
class RunSimulationTest {

    @Test
    fun `random play never breaks the rules of a run`() {
        val random = Random(20_000)
        var buys = 0
        var sells = 0
        var trips = 0
        var borrows = 0
        var repays = 0
        var deposits = 0
        var withdrawals = 0
        var upgrades = 0
        var stored = 0
        var retrieved = 0
        var soldStored = 0
        var collectorsPaid = 0
        var daysEnded = 0

        repeat(RUNS) { run ->
            var state = RunState.newRun(seed = random.nextLong())
            // Half the runs carry a debt with a far-off clock and cash to play with, so
            // the collector's visit stays payable and the godowns see goods — days that
            // pass keep draining a run that starts thin, and a broke trader stores nothing.
            if (run % 2 == 1) {
                state = state.copy(
                    cashRupees = 60_000,
                    debtRupees = 6_000,
                    debtDueDay = state.day + 10_000,
                )
            }
            repeat(MOVES_PER_RUN) {
                val action = randomAction(random)
                val outcome = Game.apply(state, action)
                if (outcome is Outcome.Done) {
                    when (action) {
                        is Action.Buy -> buys++
                        is Action.Sell -> sells++
                        is Action.Travel -> trips++
                        is Action.Borrow -> borrows++
                        is Action.Repay -> repays++
                        is Action.Deposit -> deposits++
                        is Action.Withdraw -> withdrawals++
                        is Action.BuyTransport -> upgrades++
                        is Action.Store -> stored++
                        is Action.Retrieve -> retrieved++
                        is Action.SellStored -> soldStored++
                        Action.PayCollector -> collectorsPaid++
                        Action.EndDay -> daysEnded++
                    }
                    state = outcome.state
                }
                assertTrue("cash went negative after $action", state.cashRupees >= 0)
                assertTrue("debt went negative after $action", state.debtRupees >= 0)
                assertTrue("savings went negative after $action", state.bankRupees >= 0)
                assertTrue("luggage overflowed after $action", state.luggageUsed <= state.luggageCapacity)
                assertTrue("day went backwards after $action", state.day >= 1)
                assertTrue("an empty good was listed after $action", state.holdings.values.all { it > 0 })
                assertTrue(
                    "an empty godown was listed after $action",
                    state.godowns.values.all { goods -> goods.values.all { it > 0 } && goods.isNotEmpty() },
                )
                assertTrue(
                    "a godown overflowed after $action",
                    state.godowns.values.all { it.values.sum() <= GameConstants.GODOWN_CAPACITY_UNITS },
                )
            }
        }

        assertTrue("random play should buy something", buys > 0)
        assertTrue("random play should sell something", sells > 0)
        assertTrue("random play should travel", trips > 0)
        assertTrue("random play should borrow", borrows > 0)
        assertTrue("random play should repay", repays > 0)
        assertTrue("random play should deposit", deposits > 0)
        assertTrue("random play should withdraw", withdrawals > 0)
        assertTrue("random play should upgrade luggage", upgrades > 0)
        assertTrue("random play should use the godowns", stored > 0 && retrieved > 0 && soldStored > 0)
        assertTrue("random play should meet the collector", collectorsPaid > 0)
        assertTrue("random play should end days", daysEnded > 0)
    }

    private fun randomAction(random: Random): Action = when (random.nextInt(13)) {
        0 -> Action.Buy(GoodId.entries.random(random), random.nextInt(-2, 40))
        1 -> Action.Sell(GoodId.entries.random(random), random.nextInt(-2, 40))
        2 -> Action.Borrow(random.nextLong(-1_000, 60_000))
        3 -> Action.Repay(random.nextLong(-1_000, 60_000))
        4 -> Action.Deposit(random.nextLong(-1_000, 60_000))
        5 -> Action.Withdraw(random.nextLong(-1_000, 60_000))
        6 -> Action.BuyTransport(TransportId.entries.random(random))
        7 -> Action.Store(GoodId.entries.random(random), random.nextInt(-2, 40))
        8 -> Action.Retrieve(GoodId.entries.random(random), random.nextInt(-2, 40))
        9 -> Action.SellStored(GoodId.entries.random(random), random.nextInt(-2, 40))
        10 -> Action.PayCollector
        11 -> Action.EndDay
        else -> Action.Travel(CityId.entries.random(random))
    }

    private companion object {
        const val RUNS = 50
        const val MOVES_PER_RUN = 400
    }
}
