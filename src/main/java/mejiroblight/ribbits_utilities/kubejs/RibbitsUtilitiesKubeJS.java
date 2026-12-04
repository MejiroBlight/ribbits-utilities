package mejiroblight.ribbits_utilities.kubejs;

import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondTradeCatalog;

import net.minecraft.world.item.ItemStack;

public final class RibbitsUtilitiesKubeJS {
    private RibbitsUtilitiesKubeJS() {
    }

    public static void registerFishingPondTrade(
            String id, int durationTicks, ItemStack result, ItemStack... ingredients) {
        FishingPondTradeCatalog.registerKubeJSTrade(id, durationTicks, result, ingredients);
    }

    public static void removeFishingPondTrade(String id) {
        FishingPondTradeCatalog.removeKubeJSTrade(id);
    }

    public static void clearRegisteredFishingPondTrades() {
        FishingPondTradeCatalog.clearKubeJSTrades();
    }

    public static void setDefaultFishingPondTradeEnabled(boolean enabled) {
        FishingPondTradeCatalog.setDefaultTradeEnabled(enabled);
    }

    public static void setRibbitProfessionTradesEnabled(boolean enabled) {
        FishingPondTradeCatalog.setRibbitTradesEnabled(enabled);
    }

    public static void setMusicLoopTicks(int value) {
        RibbitsUtilitiesGameplayConfig.setMusicLoopTicks(value);
    }

    public static void setFishingPondFishingIntervalTicks(int value) {
        RibbitsUtilitiesGameplayConfig.setFishingIntervalTicks(value);
    }
}
