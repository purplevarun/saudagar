# Handoff

Context for the next agent or session picking up this repo. Read `AGENTS.md` first: it holds the
rules. This file holds what is not written down anywhere else: why things are the way they are,
the local machine, known gaps, and the plan. Last updated 29 Nov 2026, at commit `37db871`.

## The goal

Build a small, ad-free, offline Android game to sideload: an **original** trading game in the
"buy low, sell high before the days run out" genre. It was inspired by the PC game Drug Lord 2,
but it is not a clone: none of that game's name, characters, art, look or content is reused,
and the theme is not about drugs.

## Decisions the user has made, and why

| Decision | Detail |
|---|---|
| Theme | A travelling trader riding trains between Indian cities, set in the year 2000. Chosen to be India-friendly and not about drugs. |
| Look | Mockup direction "C": paper and ink, map-first, serif headings. **Locked.** A grey Windows-98 restyle was tried and the user rejected it strongly. "Make it look like 2000" meant content only. |
| Era | Year-2000 prices, trade units, dates and place names (Calcutta, not Kolkata; Mumbai, Chennai, Bangalore as then). |
| Cities | Six: Mumbai, Delhi, Calcutta, Srinagar, Bangalore, Hyderabad. The user removed Jaipur, Kochi, Chennai and Varanasi. |
| Travel | A trip costs one day per rail link (the user did not object). Links are in `GameConstants.RAIL_LINKS`. |
| Font | Gelasio is bundled (user approved), a Georgia-compatible serif. Small text uses the phone's sans-serif. |
| Layout | Must survive every phone size and text-zoom setting, with good spacing. Enforced by `ScreenLayoutTest`. |
| Constants | Every number, colour, size and string in one place (user request). See `AGENTS.md`. |
| Distribution | Sideload only. Signed with a local release key, made the way the user's `coins` repo does it. No store. |
| Size | Small. The release APK is 0.91 MB. |
| Names | Decided 28 Nov 2026 (user delegated): title **Saudagar** — "trader", a rank in the ladder and the game's whole arc. Goods and ranks keep their era-real names. `applicationId` stays `com.purplevarun.trader` (invisible; renaming would orphan installed saves). |
| Repo | `purplevarun/saudagar` (was `saudagar_android`, earlier `druglord_android`; GitHub redirects old URLs). Public, because GitHub Actions would not run on the private repo (account billing block). Site: `https://purplevarun.github.io/saudagar/` served from `gh-pages/` by the pages workflow. |
| Branches | Work only on `main`. All other branches were deleted at the user's request. |
| Process | Use Matt Pocock's skills (vendored in `.agents/skills/`) and Lauren Tan's pstack (not yet added; see below). |

## Where things stand

A whole run is playable **endlessly**: home is the city's mandi with − / + to sell or buy one,
train trips that use up days, an **End day** button that passes a day in town, the sahukar,
the bank, the luggage shop and the godown in every city, random events on days that pass, a
retire-anytime end, an end screen with a rank and an ending, and a best-runs list. The clock
is the calendar now: **a day passes only on travel or End day** — city actions are free, and
waiting costs a day's keep plus a day on the collector's clock. The run and the list survive
the app being closed. Details are in the commit history (`git log`); the main pieces:

- `engine/`: `RunState` (the whole run: cash, debt, `debtDueDay`, bank, transport, godowns,
  holdings, `rngRolls`, `priceShifts`, `rumours`; plus `livingCostPerDay`, `collectorDue`,
  `isBroke`, `rank`, `movers()`), `Game.check` (pure validation) + `Game.apply` (check, move,
  land due rumours, then — only on a day that passed — roll the dice; `Outcome.Done` carries
  `events`), `passDay` (day++, both interests, godown rent, price-shift decay, living — the
  one bundle `Travel` and `Action.EndDay` share), `chargingLiving` (shortfalls land on debt),
  `Market`, `RailNetwork`, `GameCalendar`, `GameConstants.RANK_THRESHOLDS`,
  `LIVING_COST_RUPEES` (per city), `COLLECTOR_AFTER_DAYS` (10), `SURVIVAL_LOAN_RUPEES`
  (₹5,000), `TRANSPORTS`, `GODOWN_*`, the event constants (`EVENT_CHANCE_PER_CITY_DAY` for
  town days, the rail table for rail days), `RUMOUR_*`, `specialityOf(city)`
  (the lowest factor in `CITY_PRICE_FACTORS`), and `Game.applyEvent` (internal test seam).
  `Action.PayCollector` settles debt + the day's keep atomically.
- `app/`: `GameScreen` (`Phase`: `NewRun` / `Playing` / `Ended(run, ending)`; `Playing` queues
  `pendingEvents`; `Ending` = RETIRED/BROKE/COLLECTED; forced sheets render over events:
  `CollectorSheet` when `run.collectorDue`, else `BrokeSheet` when `run.isBroke`),
  `HomeScreen` = **the mandi** (header + `MandiHeader` + goods rows scroll; places chips and
  Travel/End day pinned in the footer), `MapScreen` (the rails behind `Overlay.Map`;
  `TravelSheet` renders over it and dismiss returns to the map), `Mandi` (`MandiHeader` +
  `MarketRow` — the pieces the old `MarketScreen` was made of), `RailMap`, `Sheet`,
  `FacilitiesSheets` (Sahukar/Bank/Luggage/Godown), `AmountSheet` (the exact-amount keypad;
  `KeypadSpec` = Market/Money/Godown), `EventSheet` (events + the collector and broke prompt
  sheets), `NewRunScreen` (no picker — every run is endless), `EndScreen` (per-ending line),
  `RunStore` (SharedPreferences, hand-rolled format at **v6**; v1–v5 all load — v4 debts get
  a fresh ten-day clock, v5 hears no rumours; `MAX_BEST_RUNS` = 5; `BestRun` has no run
  length any more).
- Tests: 92 engine tests (including `SurvivalTest` and the 20,000-move simulation, which now
  also plays `PayCollector`) and 2,300+ app tests (120 skipped, as designed).
  `./gradlew test` takes under a minute on this Mac. Engine tests that want a move without
  the dice use `Game.applyQuietly` (internal); UI tests drain event sheets with
  `settleEvents()`.

### Decisions made for the day model (29 Nov 2026)

The user re-anchored on the Drug Lord feel: "i dont the day to end or progress on itself
(except for travelling) i want a 'End day' button and the homescreen should'nt just be the
map!" Three home layouts were mockuped as a `prototype/home.html` page (untracked scratch —
delete it if it lingers); the user picked **mandi-first** ("very intuitive and simple").

- **Days pass only on `Action.Travel` and `Action.EndDay`** — both run the one `passDay`
  bundle. Every other action is free of keep and never moves the date.
- **Living bills per day passed**, not per action. Same-day trading can't self-profit anyway
  (the spread always loses; prices are day-seeded), so free actions aren't an exploit —
  *waiting* is what costs.
- **Event rolls only on day-passes**: rail days roll the rail table; EndDay rolls the town
  table at `EVENT_CHANCE_PER_CITY_DAY` = 0.35 (was `EVENT_CHANCE_PER_CITY_ACTION` 0.05,
  which at ~15 moves/day worked out about the same). Errands are quiet.
- **Home is the mandi; the map is `Overlay.Map`** — a surface, not a sheet: `TravelSheet`
  renders on top of it and its dismiss (and Back) returns to the map. `Overlay.Market` is
  gone; the saver still maps an old "market" string to `Map`.
- **Layout rule kept**: the header + mandi scroll with the goods rows; the places chips and
  the Travel/End day pair stay pinned in the footer (the first attempt pinned all four and
  `ScreenLayoutTest` caught the buttons squeezed to 0px).
- `MarketScreen.kt` became `Mandi.kt` (header + row pieces); `MapScreen.kt` is new;
  `SecondaryButton` was added for the Travel half of the footer pair.
- **The market keypad is gone** (user, 29 Nov): rows are `− sell all buy all +` —
  `buy all` = `state.maxBuyable` units, `sell all` = everything held. `KeypadSpec.Market`
  is deleted; the exact-amount keypad survives only on money and godown surfaces.
  `MarketRow` now takes one `onAction: (Action) -> Unit`.
- Balance: `BalanceTest`'s bot needed no strategy changes — free actions mean it just never
  starves its pocket. 300 runs: ~99% thriving, median day-60 worth ~₹8.9 lakh.

### Decisions made for slice 7 (28 Nov 2026)

The rest of the mockup — movers, rumours, specialities:

- **Movers** (user: "u decide"): `RunState.movers()` = this mandi's biggest day-to-day
  changes (the same `changePercentOf` each row shows), top 3 shown as "▲ onions 32% ·
  ▼ chai 23%" under the market title. Honest data, no new state.
- **Rumours** (user: hints at real swings): `GameEvent.RumourTip` joins the event table
  (~20–30% of rolls). It names a city, a good, and a direction; `RUMOUR_*` constants set
  2–5 days out at ±30–90%. `RUMOUR_DUD_CHANCE` = 25% — a dud is told but schedules
  nothing, and the trader can never confirm which kind it heard. True rumours wait in
  `RunState.rumours`; `landingRumours` runs after every move (in `apply` *and*
  `applyQuietly` — a landing is the day's doing, not luck), turns the due ones into
  `priceShifts` via the same `saturating` cap, and tells each with
  `GameEvent.RumourLanded` ("the word was right").
- **Specialities** (user: flavour + edge): the edge already existed — `CITY_PRICE_FACTORS`
  gives every city its cheapest good (kesar 0.6 Srinagar … onions 0.7 Mumbai, verified by
  `each city's speciality is cheapest there`). `specialityOf` derives the min factor so
  the header line "the cheap buy here: onions" can never drift out of sync with it.
- Placement (agent's call, user deferred): both lines live under the market title;
  rumours arrive and land as event sheets.

### Decisions made for slice 6 (27 Nov 2026)

The exact-amount keypad, on every money and goods surface:

- **Entry is both** (user): a small "exact" chip on every amount row AND long-press on the
  existing chips and −/+ buttons (`combinedClickable` on `RoundButton`/`AmountChip`).
- **Everywhere** (user): market rows, godown store/take/sell-stored, sahukar borrow/repay,
  bank deposit/withdraw. `KeypadSpec` (Market/Money/Godown) describes what is being counted;
  `AmountSheet` renders digits + a live count ("15 quintal" / "₹7,500") and one or two
  confirms that enable only when `Game.check` would take the move. The market keypad offers
  **both Buy and Sell** — one entry, either direction. Confirming clears the digits and
  keeps the sheet open for another entry.
- **No Max button** (user: skip it) — the All chips on facility rows already cover it.
- **The keypad is not an `Overlay`**: `Phase.Playing.keypad` is a separate field so it
  floats over whatever opened it (the market, a facility sheet) instead of replacing it.
  It serializes into the phase saver; the typed digits reset on any restore — fine.
  Back closes the keypad before the overlay under it.
- **Market rows restructured for it**: price now sits right-aligned *above* the
  − / exact / + cluster instead of beside it — three controls beside a price overflowed
  280–320 dp screens at text ×1.5+. This is the first change to the approved row shape;
  it was forced by the new control, not a restyle.

### Decisions made for the survival pivot (27 Nov 2026)

The user steered hard toward the Drug Lord 2 loop: "it's a casual game… completely removing the
day limit… food and living expenses each day… when u hit 0 u can get a prompt to borrow money,
if already in debt, u cant borrow anymore — this is impt… the sharks will come to collect after
X days and if u dont pay them back they will kill u."

- **No day limit at all** — `runLengthDays`, `daysLeft`, `isEndless`, `isOnLastDay`,
  `NOT_ENOUGH_DAYS`, the length picker, the last-day finish button and the progress bar are all
  gone. The header reads "Day N"; ending is always a retirement or a death.
- **Living costs**: every move bills one day at the city's rate (`LIVING_COST_RUPEES`: Mumbai
  ₹120 … Srinagar ₹60); rail days bill at the destination's rate. Agent's call (user deferred)
  — per-move keeps the pressure constant and the city choice meaningful. What cash can't cover
  lands on the sahukar debt, exactly like unpaid godown rent.
- **One loan at a time** (user): `Borrow` rejects with `ALREADY_OWES` while debt stands. The
  ₹5,000 starting debt therefore locks borrowing until repaid — the user's rule working as
  stated, and it makes the collector's first deadline (day 10) the game's opening pressure.
- **Broke = nothing left at all** (user): `isBroke` = cash ≤ 0, bank ≤ 0, nothing carried,
  nothing stored → `BrokeSheet`: borrow ₹5,000 (`SURVIVAL_LOAN_RUPEES`) if debt-free, else only
  "It's over". The sheet cannot be dismissed.
- **The collector** (user: 10 days, pay-or-die prompt): `debtDueDay` is set when debt goes
  0 → positive and cleared when it hits 0. `collectorDue` when the day reaches it →
  `CollectorSheet`: `Action.PayCollector` (cash first, then bank) or death. Paying itself
  costs a day's living — pay the man and go broke, and the broke prompt follows.
- **Endings**: `Phase.Ended` carries `Ending.RETIRED` / `BROKE` / `COLLECTED`; the end screen
  says which. Dead runs still land on the best-runs list.
- **Sheet render order** in `GameScreenContent`: overlay sheets → `EventSheet` (queued) →
  `CollectorSheet` → `BrokeSheet` — each higher one can starve the ones below, which is
  intended: the collector's knock matters more than the day's news.
- **Saved format v5**: `run.length` is gone, `run.dueDay` added. A v4 run loads with a fresh
  ten-day clock on any debt it owes. `BestRun` dropped its length field (days survived is kept).
- **Interest and rent still tick only on days that pass** — rail days and bandh days — not per
  move; the simulation would otherwise compound 8% per tap.

### Decisions made for slice 4 (27 Nov 2026)

- Godown in every city: fixed capacity 500 units (`GODOWN_CAPACITY_UNITS`), ₹50/day per city
  holding goods (`GODOWN_DAILY_RENT_RUPEES`), billed inside `apply(Travel)` — unpaid rent lands
  on the debt. Agent-chosen capacity; user picked rent-only pricing, in-person selling.
- Stashed goods count in net worth at their city's price (`priceOfIn`) and are safe from
  pickpockets and checkposts — the strategic reason to stash.
- Store/Retrieve/SellStored actions; `NOT_ENOUGH_STORED`/`GODOWN_FULL` rejections; a fourth
  places chip opens `GodownSheet` (per-good stow/take rows, elsewhere-stashes listed read-only).

### Decisions made for slice 3 (27 Nov 2026)

- All four event families fire **on every move**: 5% per city action, 22% per day on the
  rails (`EVENT_CHANCE_PER_CITY_ACTION`/`EVENT_CHANCE_PER_TRAVEL_DAY`). Deterministic: the
  roll comes from `seed` + `rngRolls`, so the same run replays the same luck.
- Pickpockets take 5–15% of pocket cash (never the bank). Checkposts take a 10% bribe, or
  20% of one good when the pocket is empty. A bandh adds a day — plus a day's interest both
  ways. Mandi news (`PriceSwing`) swings one good ±40–120% in the current city.
- Saturation is **both ways and priced into the trade**: a buy or sell shifts the local
  price ±10 bp per unit (cap ±60%, `PRICE_SHIFT_CAP_BP`) *before* the trade prices, so a
  heavy sell eats its own dump and there is no free round trip. Shifts halve each travel
  day. Small buys can nudge < ₹1 and vanish — that's honest rounding, not a bug.
- UI is a one-tap sheet per the user's call: events land in `pendingEvents` and are told
  one at a time on top of whatever is open. They are not saved: restoring mid-run skips
  the telling but keeps the effects.
- `Game.check` is the pure validation the sheets use to grey out impossible moves; earlier
  they called `Game.apply` and would have burned dice rolls on a discarded outcome.

### Decisions made for slice 2 (27 Nov 2026)

- Sahukar: borrow any amount and repay, in every city, at 8% a day compounding on each travel
  day. Bank: one account in every city, pickpocket-safe, 1% a day on travel days. Both accrue
  inside `Game.apply(Travel)`, not on a timer.
- Luggage ladder: jhola 100 (start) → trunk 250 ₹4,000 → tempo 600 ₹15,000 → truck 1,500
  ₹50,000. `RunState.luggageCapacity` is now derived from the transport, not stored.
- Facilities live in the drawer's "places" chips (sahukar/bank/luggage), each opening a sheet.
  Chips are verb + amount (`Borrow ₹1,000`, `All`) — long labels overflowed the sheet at
  text-zoom x2.0. The places row itself scrolls inside a capped height for the same reason.

### Decisions made for slice 1 (27 Nov 2026)

- Retire-anytime "End the run" lives in the header; a prominent "Finish the run" button appears
  pinned above the market drawer on the last day of finite runs. Both confirm through
  `EndRunSheet`. Endless runs only get the retire button.
- Score = final net worth (goods liquidated at the last day's prices, minus debt). User's call.
- Endless is a real option: `ENDLESS_RUN_LENGTH_DAYS = Int.MAX_VALUE`; header shows
  "Day N · endless" and no progress bar.
- Ranks are a placeholder Hindi ladder: Divala < 0, Thelawala ≥ 0, Dukandaar ≥ ₹25k,
  Saudagar ≥ ₹1L, Seth ≥ ₹10L, Crorepati ≥ ₹1Cr. Thresholds are guesses; tune in the balance pass.
- App opens on the new-run screen when no run is saved, resumes mid-run when one is.

## Known gaps and open points

- **Prices:** four of the eight base prices are estimates with no year-2000 source: onions,
  basmati, silk sarees, kesar — a later verification pass found each inside a plausible
  year-2000 range, but nothing citeable. Gold, cotton, masala (black pepper) and chai are
  sourced. Each is flagged `SOURCED` or `ESTIMATE` in `GameConstants.GOODS`.
- **Tuning I chose, never confirmed by the user:** 100
  luggage slots with every unit taking one slot, the city price table and each good's
  volatility, the living-cost table (₹60–₹120/city), the ten-day collector clock, the ₹5,000
  survival loan, the ₹50,000 borrow cap, 500-unit godowns at ₹50/day, transport prices
  ₹6k/₹25k/₹90k. The balance pass (`e142d36`) tuned the spreads and transport prices against
  a bot simulation; the bands it asserts live in `BalanceTest`.
- **The starting stake is the user's call, not a leftover:** ₹5,000 cash IS the sahukar's
  loan — every rupee owed from day one, net worth zero. It replaced an earlier ₹10k-cash +
  ₹5k-debt start the user called wrong logic; the new-run screen's `intro_story` line tells
  the player the premise (loan, daily rate, collector in ten). The economy is harsher for
  it — `BalanceTest`'s bands were retuned to match.
- **The gentling pass (user's call):** sahukar 8%→**3%/day** (the day-11 ask drops from
  ~₹10.8k to ~₹6.7k on the starting loan), goods detuned so ₹5k buys into most of the
  mandi — onions 300, cotton 1.2k, basmati 1.8k, chai 2.4k, masala 3.2k; silk 9k, kesar 18k
  and gold 45k stay the ladder's top (gold alone keeps `SOURCED`) — then keep halved
  (₹30–₹60/city), pickpocket 5–15% of cash, checkpost min bribe ₹250 for easy-to-moderate:
  sim p10 days-lasted 19, broke ~21%, thriving ~76%.
- **Daily tip:** `Market.tipOfDay(seed, day)` returns the (city, good) the seeded wobble
  moves most tomorrow — shown on the mandi as "the word: X may run cheap/dear in Y
  tomorrow". Always true of the base drift; landed events can still falsify it.
- **The plan is fully built and v1.0.0 is released.** Signed APK verified installing over an
  existing copy (same signature, saved run intact). Vocabulary lives in `GLOSSARY.md`;
  the two load-bearing decisions are recorded in `docs/adr/`.
- **Saved-state format is v6.** `RunStore` reads v1–v5 (v4 debts get a fresh ten-day clock,
  v5 loads with no rumours). A format change still needs a bump or saved runs silently
  reset.
- **Android 7 (API 24-25):** bold Gelasio renders as regular, because those versions cannot pick
  a weight from a variable font. Never tested on a real old phone.
- **Agent skills:** confirmed loading in Devin (a Devin session saw `.devin/skills/` entries)
  and Windsurf (its rules injected). Copilot untested; it may need skills switched on in its
  settings.
- **pstack checked and deliberately not vendored.** It's Lauren Tan's stack at
  `github.com/cursor/plugins` under `pstack/` — MIT licensed (© Lauren Tan), so vendoring is
  allowed with the notice kept, same as the Pocock skills. But it is a 68-skill routing stack
  (poteto-mode, arena, swarm, interrogate, playbooks) that overlaps the curated set — `tdd`,
  `interrogate` vs `code-review`, `technical-writing` vs `writing-for-agents`. If pieces are
  wanted, adopt selectively (interrogate/arena/swarm have no equivalents here) using the same
  pinned-commit + `LICENSE-pstack.txt` pattern in `sync_agent_skills.py`.
- **The keystore exists only at the repo root.** `release.keystore` + `keystore.properties`
  (gitignored) are the only copies — the user had all backup zips deleted. If they are lost,
  installed copies must be uninstalled before an update; if they leak, the release key is
  compromised.

## The plan

Each item is a vertical slice: engine test-first, then screens, then the size and zoom tests,
then a check on the emulator, then commit and push to `main`.

1. ~~End of run and saving.~~ **Done** in `a2ddbd4` (issue #1).
2. ~~Sahukar and bank.~~ **Done** in `6cd0668` (issue #2): 8%/day debt, 1%/day pickpocket-safe
   savings, jhola→truck upgrades, places chips in the drawer opening sheets.
3. ~~Random events.~~ **Done** in `3d27009` (issue #3): pickpockets, checkposts, bandhs and
   mandi news on every move; trades move the local price, which fades each travel day.
4. ~~Godown.~~ **Done** in `ae79477` (issue #4): a 500-unit store per city at ₹50/day, billed
   on the rails, safe from the road's hazards.
5. ~~Survival loop.~~ **Done** in `05691c3` (issue #5): endless runs, per-city living costs on
   every move, one loan at a time, the collector's ten-day pay-or-die, broke-or-borrow endings.
6. ~~Exact amounts.~~ **Done** in `470c2bd` (issue #6): an "exact" chip + long-press on
   every amount row opens one shared keypad; confirms validate live; no Max button.
7. ~~The rest of the mockup.~~ **Done** in `fc9f73e` (issue #7): movers ticker and
   speciality line in the market header; rumours that land (or dud) as real swings.
8. ~~Naming pass.~~ **Done** in `c977611` (issue #8): the game is **Saudagar**; repo renamed
   `purplevarun/saudagar`; goods/ranks unchanged; `applicationId` unchanged. The local
   dir is still `druglord_android` on disk — renaming the working directory was deliberately
   skipped; do it between sessions if wanted.
9. ~~Balance pass.~~ **Done** in `e142d36` (issue #9): `BalanceTest` plays 300 seeded runs of
   decent casual play and pins the tuned feel. Also shipped engine fixes it exposed:
   PayCollector settles debt + keep atomically, passive debt gets a deadline, borrowing is
   capped at ₹50,000, `maxBuyable` prices post-shift. Factor spreads compressed to ~0.75–1.25,
   transports ₹6k/₹25k/₹90k, chai marked SOURCED (₹60–103/kg, 2000 Calcutta auctions).
10. ~~Releases.~~ **Done** in `21b050c` + `c837a2f` (issue #10), reworked to calendar
    versions: `scripts/release.py` reads `.version` (`YYYY.MM.DD.XX` — date + per-day
    counter, same as the coins repo), rewrites the version in `app/build.gradle.kts`
    (versionCode is year·1e6+month·1e4+day·1e2+build), runs the suite, builds and
    signature-checks the APK, tags `v<version>`, pushes, and attaches
    `saudagar-<version>.apk` to a GitHub release. **v1.0.0 shipped** (semver, before the
    switch); **v2026.11.29.00** is the first calendar release.

## This machine

This is now a **Mac** (`/Users/ritikasaxena/Desktop/Varun/druglord_android`), not the Windows PC
the earlier notes describe.

- **JDK 17:** `~/Library/Java/JavaVirtualMachines/ms-17.0.20.1` — Gradle's `jvmToolchain(17)`
  finds it on its own; `JAVA_HOME` does not need exporting. (JDK 21 is the shell default.)
- **Android SDK:** `~/Library/Android/sdk` (platform 36, build-tools 35 + 36). `local.properties`
  with `sdk.dir` was missing and has been created — it is gitignored, so recreate it on any
  fresh clone. `adb`/`emulator` come from Homebrew, not the SDK dir.
- **Emulator:** `Local_AVD`, shows as `emulator-5554`, 1080x2400. Start it with
  `emulator -avd Local_AVD`. To screenshot: `adb exec-out screencap -p > shot.png`.
  To tap through the UI: `adb shell uiautomator dump /sdcard/ui.xml` for bounds, then
  `adb shell input tap x y`. After changing font scale or rotation for a check, set them back.
- **Build stack:** Gradle 9.3.1, Android Gradle plugin 8.13.1, Kotlin 2.1.20, Compose BOM
  2025.05.00, Robolectric 4.15.1.
- **GitHub:** `gh` is signed in as `purplevarun`. Issue tracker is live: #1 was this slice.

## Gotchas already hit

- **`hasVisualOverflow`:** in Compose it also flags text that is merely shorter than its line,
  so the layout test checks height overflow and line widths instead.
- **Split words:** a row squeezed narrower than its longest word splits the word ("Basmat|i")
  rather than clipping it. The layout test checks for this; it was proven to catch it.
- **Bundled font weights:** with a variable font file, declaring a weight is not enough; each
  weight must be selected with `FontVariation`. `DisplayFontTest` guards this.
- **Back button in tests:** wait for idle before pressing back, or the back handler is not
  registered yet.
- **Emulator tap coordinates:** screenshot pixels are scaled; taps must use the bounds from
  `adb shell uiautomator dump`, not the screenshot. Tapping scaled coordinates hits the scrim
  and silently dismisses sheets (hit twice).
- **Deterministic events:** a UI test that must see an event finds it by scanning `rngRolls`
  and calling `Game.apply` until `Done.events` is non-empty, then starts the run with that
  count — no flakiness, no mocking.
- **Release builds:** unit tests are switched off for the release build, because the UI tests
  need the debug-only test activity.
- **Git remote is HTTPS, not SSH.** The Mac's SSH key belongs to `ritika-tw`, who has no access;
  pushes authenticate as `purplevarun` through `gh`'s credential helper. Setting the remote to a
  `git@github.com:` URL breaks pushes (hit once during the repo rename).
- **Balance harness is the tuning instrument.** `BalanceTest` in engine tests plays a bot over
  300 fixed seeds and prints a report (survival, wealth curve, endings, cash flows) to the
  test's `system-out`. Tune `GameConstants`, re-run `./gradlew :engine:test`, read
  `engine/build/test-results/test/TEST-...BalanceTest.xml`. Set `TRACE_ONE` true to narrate
  one run move by move — the only way several bot-pathology bugs were found.

## Suggested skills

- `grilling` before each slice: all eight shipped slices were decided by asking the open
  questions directly, or by the agent when the user delegates (slice 8).
- `to-spec`, then `to-tickets`, to put the slice into GitHub Issues (the tracker is set up;
  neither skill is vendored here yet, issues were written by hand so far).
- `tdd` while building. The agreed seams: `Game.apply`/`RunState` for rules,
  `GameFlowTest` / `ScreenLayoutTest` for screens, `RunStoreTest` for persistence.
- `prototype` for a new screen whose look is not settled. Show it in the approved style.
- `code-review` before each commit, and `diagnosing-bugs` for anything that is not obvious.
- `handoff` at the end of the next session, to refresh this file.
