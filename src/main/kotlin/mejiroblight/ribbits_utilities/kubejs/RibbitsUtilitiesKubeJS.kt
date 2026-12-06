package mejiroblight.ribbits_utilities.kubejs

import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig
import mejiroblight.ribbits_utilities.fishingpond.FishingPondTradeCatalog
import net.minecraft.world.item.ItemStack

object RibbitsUtilitiesKubeJS {
    @JvmStatic
    fun registerFishingPondTrade(
        id: String,
        durationTicks: Int,
        result: ItemStack,
        vararg ingredients: ItemStack
    ) {
        FishingPondTradeCatalog.registerKubeJSTrade(id, durationTicks, result, *ingredients)
    }

    @JvmStatic
    fun removeFishingPondTrade(id: String) {
        FishingPondTradeCatalog.removeKubeJSTrade(id)
    }

    @JvmStatic
    fun clearRegisteredFishingPondTrades() {
        FishingPondTradeCatalog.clearKubeJSTrades()
    }

    @JvmStatic
    fun setDefaultFishingPondTradeEnabled(enabled: Boolean) {
        FishingPondTradeCatalog.setDefaultTradeEnabled(enabled)
    }

    @JvmStatic
    fun setRibbitProfessionTradesEnabled(enabled: Boolean) {
        FishingPondTradeCatalog.setRibbitTradesEnabled(enabled)
    }

    @JvmStatic
    fun setMusicLoopTicks(value: Int) {
        RibbitsUtilitiesGameplayConfig.setMusicLoopTicks(value)
    }

    @JvmStatic
    fun setFishingPondFishingIntervalTicks(value: Int) {
        RibbitsUtilitiesGameplayConfig.setFishingIntervalTicks(value)
    }
}
