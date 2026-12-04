# Ribbits Utilities

A NeoForge 1.21.1 add-on for Ribbits, adding fishing ponds, trade boxes,
performance stands, and a Ribbits field guide. Its screens are built with
LDLib2. Ribbits, LDLib2, and Patchouli are required dependencies.

## KubeJS integration

KubeJS is optional. When installed, startup scripts can use the
`RibbitsUtilitiesConfig` binding. For example, save this as
`kubejs/startup_scripts/ribbits_utilities.js`:

```js
RibbitsUtilitiesConfig.setFishingPondMaxMotivation(30000)
RibbitsUtilitiesConfig.setFishingPondTradeMotivationCost(1500)
RibbitsUtilitiesConfig.setMusicLoopTicks(900)
RibbitsUtilitiesConfig.setFishingPondMotivationDecayTicksPerPoint(4)
RibbitsUtilitiesConfig.setFishingPondFishingIntervalTicks(1200)
RibbitsUtilitiesConfig.setLowMotivationThresholdPercent(50)
RibbitsUtilitiesConfig.setLowMotivationFishingSpeedPercent(50)
RibbitsUtilitiesConfig.setPerformanceStandDailyCost(Item.of('minecraft:diamond', 2))

RibbitsUtilitiesConfig.registerFishingPondTrade(
  'kubejs:amethyst_to_emerald',
  200,
  Item.of('minecraft:emerald', 2),
  Item.of('minecraft:amethyst_shard', 4),
  Item.of('minecraft:coal', 1)
)
```

Trade inputs are `ItemStack` arguments, so their counts define required
quantities. Trade duration and fishing interval are in ticks. Motivation decay
is specified as ticks per motivation point; low-motivation speed and threshold
are percentages. `setMusicLoopTicks` changes the shared music loop duration and
the time used for motivation recovery. The performance stand accepts cooked cod
or cooked salmon by default; `setPerformanceStandDailyCost` replaces that with
the specified item and stack count. Call `resetPerformanceStandDailyCost()` to
restore the default.

Defaults are 24,000 maximum motivation, 2,400 motivation consumed per completed
trade, an 886-tick music loop, 2 ticks per point of passive motivation decay, a
1,200-tick fishing interval, and 50% low-motivation threshold and fishing speed.

Trades can be removed by ID with `removeFishingPondTrade(id)`. The default trade
and Ribbits profession offers can also be toggled with
`setDefaultFishingPondTradeEnabled(boolean)` and
`setRibbitProfessionTradesEnabled(boolean)`.
`clearRegisteredFishingPondTrades()` clears trades added through this KubeJS
API.
