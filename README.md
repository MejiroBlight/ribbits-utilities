# Ribbits Utilities

A NeoForge 1.21.1 add-on for Ribbits, adding fishing ponds, trade boxes,
performance stands, and a Ribbits field guide. Its screens are built with
LDLib2. Ribbits, LDLib2, and Patchouli are required dependencies.

## KubeJS integration

KubeJS is optional. When installed, startup scripts can use the
`RibbitsUtilitiesConfig` binding. For example, save this as
`kubejs/startup_scripts/ribbits_utilities.js`:

```js
RibbitsUtilitiesConfig.setMusicLoopTicks(900)
RibbitsUtilitiesConfig.setFishingPondFishingIntervalTicks(1200)

RibbitsUtilitiesConfig.registerFishingPondTrade(
  'kubejs:amethyst_to_emerald',
  200,
  Item.of('minecraft:emerald', 2),
  Item.of('minecraft:amethyst_shard', 4),
  Item.of('minecraft:coal', 1)
)
```

Trade inputs are `ItemStack` arguments, so their counts define required
quantities. Trade duration and fishing interval are in ticks. Fishing ponds
trade whenever a trade is selected and fish at a constant rate while not
trading. `setMusicLoopTicks` changes the duration of one music loop; the default
is 886 ticks. The default fishing interval is 1,200 ticks.

The performance stand does not consume fuel. Its settings control music and
ambient sound volume, maximum performance loops, and a daily automatic
performance time. Redstone input at its note block also starts a performance.
Music and ambient sound settings apply within 16 blocks, and nearby Fishing
Pond Ribbits join the band when the stand Ribbit starts performing.

Trades can be removed by ID with `removeFishingPondTrade(id)`. The default trade
and Ribbits profession offers can also be toggled with
`setDefaultFishingPondTradeEnabled(boolean)` and
`setRibbitProfessionTradesEnabled(boolean)`.
`clearRegisteredFishingPondTrades()` clears trades added through this KubeJS
API.

## Multiblock activation

Sneak and use a maraca on the center amethyst block of a fishing pond or
performance stand while the required items are in your inventory. Requirements
are loaded from datapack JSON files:

- `data/ribbits_utilities/multiblock_activations/fishing_pond.json`
- `data/ribbits_utilities/multiblock_activations/performance_stand.json`

Each file contains a `requirements` array. Use `item` for an exact item or
`tag` for an item tag; each entry also has a required `count`:

```json
{
  "requirements": [
    { "item": "minecraft:cod", "count": 6 },
    { "tag": "c:music_disks", "count": 1 }
  ]
}
```

In Survival mode, items are consumed only when activation succeeds. The exact
consumed stacks are saved with the multiblock and fully returned when it is
dismantled. Creative players must still carry the requirements, but do not
consume them. The included datapack files define the default requirements and
can be overridden by another datapack.
