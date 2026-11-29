package com.purplevarun.trader.engine

import com.purplevarun.trader.engine.GoodId.COTTON
import com.purplevarun.trader.engine.GoodId.GOLD
import com.purplevarun.trader.engine.GoodId.ONIONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {

    private val start = RunState.newRun(seed = 42)

    @Test
    fun `a new run starts in Mumbai on day 1 with 10,000 cash, 5,000 debt and empty luggage`() {
        assertEquals(CityId.MUMBAI, start.city)
        assertEquals(1, start.day)
        assertEquals(10_000L, start.cashRupees)
        assertEquals(5_000L, start.debtRupees)
        assertEquals(0, start.luggageUsed)
        assertEquals(100, start.luggageCapacity)
    }

    @Test
    fun `buying takes the price from cash and puts the goods in the luggage`() {
        val after = done(Game.applyQuietly(start, Action.Buy(ONIONS, 3)))
        // The order nudged the price up a touch and the goods were charged at the moved
        // price; trading takes no day and costs no keep — only travel and End day do.
        assertEquals(10_000L - 3 * after.priceOf(ONIONS), after.cashRupees)
        assertEquals(1, after.day)
        assertEquals(3, after.held(ONIONS))
        assertEquals(3, after.luggageUsed)
    }

    @Test
    fun `selling back what was just bought loses a little to the market`() {
        val bought = done(Game.applyQuietly(start, Action.Buy(COTTON, 2)))
        val sold = done(Game.applyQuietly(bought, Action.Sell(COTTON, 2)))
        // The buy pushed the price up and the sell pulled it back: the spread is the
        // market's cut, and the day never moved so living was never billed.
        assertTrue(sold.cashRupees < 10_000)
        assertTrue(sold.cashRupees >= 10_000 - bought.priceOf(COTTON))
        assertEquals(1, sold.day)
        assertEquals(0, sold.held(COTTON))
        assertFalse("nothing left of a good means it is not listed at all", COTTON in sold.holdings)
    }

    @Test
    fun `buying changes net worth only by the market's spread`() {
        val loaded = done(Game.applyQuietly(start, Action.Buy(COTTON, 4)))
        assertEquals(5_000L, start.netWorthRupees)
        assertTrue(loaded.netWorthRupees <= 5_000L)
    }

    @Test
    fun `ending the day takes the day and bills the city's keep`() {
        val after = done(Game.applyQuietly(start, Action.EndDay))
        assertEquals(2, after.day)
        assertEquals(10_000L - start.livingCostPerDay, after.cashRupees)
    }

    @Test
    fun `ending the day ticks interest, rent and the decay of old news`() {
        val rich = start.copy(
            bankRupees = 1_000L,
            godowns = mapOf(CityId.CALCUTTA to mapOf(ONIONS to 10)),
            priceShifts = listOf(PriceShift(CityId.MUMBAI, ONIONS, 1_000)),
        )
        val after = done(Game.applyQuietly(rich, Action.EndDay))
        assertEquals(2, after.day)
        assertEquals(
            (5_000L * 1.08).toLong(),
            after.debtRupees,
        )
        assertEquals((1_000L * 1.01).toLong(), after.bankRupees)
        val spent = rich.livingCostPerDay + GameConstants.GODOWN_DAILY_RENT_RUPEES
        assertEquals(rich.cashRupees - spent, after.cashRupees)
        assertEquals(500, after.priceShifts.single().basisPoints)
    }

    @Test
    fun `ending the day with an empty pocket lands the keep on the debt, with its own clock`() {
        val skint = start.copy(cashRupees = 0L, debtRupees = 0L, debtDueDay = 0)
        val after = done(Game.applyQuietly(skint, Action.EndDay))
        assertEquals(skint.livingCostPerDay, after.debtRupees)
        assertEquals(2 + GameConstants.COLLECTOR_AFTER_DAYS, after.debtDueDay)
    }

    @Test
    fun `the collector's deadline arrives by ending days`() {
        var state = start
        repeat(GameConstants.COLLECTOR_AFTER_DAYS - 1) {
            state = done(Game.applyQuietly(state, Action.EndDay))
        }
        assertEquals(GameConstants.COLLECTOR_AFTER_DAYS, state.day)
        assertFalse(state.collectorDue)
        state = done(Game.applyQuietly(state, Action.EndDay))
        assertTrue(state.collectorDue)
    }

    @Test
    fun `errands do not roll the dice, but ending the day can`() {
        val rolled = done(Game.apply(start, Action.Deposit(1_000L)))
        assertEquals(0L, rolled.rngRolls)
        var eventful = false
        var seed = 1L
        while (!eventful && seed <= 200L) {
            val outcome = Game.apply(RunState.newRun(seed), Action.EndDay)
            val endState = done(outcome)
            if ((outcome as Outcome.Done).events.isNotEmpty()) eventful = true
            seed++
        }
        assertTrue("ending the day should be able to bring an in-town event", eventful)
    }

    @Test
    fun `you cannot spend more cash than you have`() {
        rejected(Rejection.NOT_ENOUGH_CASH, Game.applyQuietly(start, Action.Buy(GOLD, 1)))
    }

    @Test
    fun `you cannot carry more than the luggage holds`() {
        val rich = start.copy(cashRupees = 100_000_000)
        val full = done(Game.applyQuietly(rich, Action.Buy(ONIONS, 100)))
        rejected(Rejection.NOT_ENOUGH_LUGGAGE_SPACE, Game.applyQuietly(full, Action.Buy(ONIONS, 1)))
        rejected(Rejection.NOT_ENOUGH_LUGGAGE_SPACE, Game.applyQuietly(rich, Action.Buy(COTTON, 101)))
    }

    @Test
    fun `you cannot sell more than you carry`() {
        rejected(Rejection.NOT_ENOUGH_HELD, Game.applyQuietly(start, Action.Sell(ONIONS, 1)))
        val two = done(Game.applyQuietly(start, Action.Buy(ONIONS, 2)))
        rejected(Rejection.NOT_ENOUGH_HELD, Game.applyQuietly(two, Action.Sell(ONIONS, 3)))
    }

    @Test
    fun `quantities must be at least one`() {
        rejected(Rejection.NOT_A_POSITIVE_QUANTITY, Game.applyQuietly(start, Action.Buy(ONIONS, 0)))
        rejected(Rejection.NOT_A_POSITIVE_QUANTITY, Game.applyQuietly(start, Action.Sell(ONIONS, -1)))
    }

    @Test
    fun `the most you can buy is set by cash or by luggage space, whichever runs out first`() {
        val price = start.priceOf(ONIONS)
        assertEquals(7, start.copy(cashRupees = price * 8 - 1).maxBuyable(ONIONS))
        val nearlyFull = start.copy(cashRupees = 100_000_000, holdings = mapOf(COTTON to 95))
        assertEquals(5, nearlyFull.maxBuyable(ONIONS))
        assertEquals(0, start.maxBuyable(GOLD))
    }

    @Test
    fun `travelling moves you and spends the days the trip takes, keeping goods and billing your keep`() {
        val loaded = done(Game.applyQuietly(start, Action.Buy(ONIONS, 5)))
        val arrived = done(Game.applyQuietly(loaded, Action.Travel(CityId.SRINAGAR)))
        assertEquals(CityId.SRINAGAR, arrived.city)
        assertEquals(3, arrived.day)
        // Two rail days, each lived at Srinagar's rate.
        assertEquals(loaded.cashRupees - 2 * arrived.livingCostPerDay, arrived.cashRupees)
        assertEquals(5, arrived.held(ONIONS))
    }

    @Test
    fun `travelling to where you already are is not a trip`() {
        rejected(Rejection.ALREADY_THERE, Game.applyQuietly(start, Action.Travel(CityId.MUMBAI)))
    }

    private fun done(outcome: Outcome): RunState {
        check(outcome is Outcome.Done) { "expected the action to go through, but it was $outcome" }
        return outcome.state
    }

    private fun rejected(expected: Rejection, outcome: Outcome) {
        assertEquals(Outcome.Rejected(expected), outcome)
    }
}
