package mejiroblight.ribbits_utilities;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RibbitsUtilitiesGameplayConfig {
    private static volatile int maxMotivation = 24_000;
    private static volatile int tradeMotivationCost = 2_400;
    private static volatile int musicLoopTicks = 886;
    private static volatile int motivationDecayTicksPerPoint = 2;
    private static volatile int fishingIntervalTicks = 20 * 60;
    private static volatile int lowMotivationThresholdPercent = 50;
    private static volatile int lowMotivationFishingSpeedPercent = 50;
    private static volatile Item performanceStandDailyCostItem;
    private static volatile int performanceStandDailyCostCount = 1;

    private RibbitsUtilitiesGameplayConfig() {
    }

    public static int maxMotivation() {
        return maxMotivation;
    }

    public static void setMaxMotivation(int value) {
        maxMotivation = requireRange("max motivation", value, 1, Short.MAX_VALUE);
    }

    public static int tradeMotivationCost() {
        return tradeMotivationCost;
    }

    public static void setTradeMotivationCost(int value) {
        tradeMotivationCost = requireRange("trade motivation cost", value, 0, 1_000_000);
    }

    public static int musicLoopTicks() {
        return musicLoopTicks;
    }

    public static void setMusicLoopTicks(int value) {
        musicLoopTicks = requireRange("music loop ticks", value, 1, Short.MAX_VALUE);
    }

    public static int motivationDecayTicksPerPoint() {
        return motivationDecayTicksPerPoint;
    }

    public static void setMotivationDecayTicksPerPoint(int value) {
        motivationDecayTicksPerPoint =
                requireRange("motivation decay ticks per point", value, 1, 1_000_000);
    }

    public static int fishingIntervalTicks() {
        return fishingIntervalTicks;
    }

    public static void setFishingIntervalTicks(int value) {
        fishingIntervalTicks = requireRange("fishing interval ticks", value, 1, 1_000_000);
    }

    public static int lowMotivationThresholdPercent() {
        return lowMotivationThresholdPercent;
    }

    public static void setLowMotivationThresholdPercent(int value) {
        lowMotivationThresholdPercent =
                requireRange("low motivation threshold percent", value, 0, 100);
    }

    public static int lowMotivationFishingSpeedPercent() {
        return lowMotivationFishingSpeedPercent;
    }

    public static void setLowMotivationFishingSpeedPercent(int value) {
        lowMotivationFishingSpeedPercent =
                requireRange("low motivation fishing speed percent", value, 0, 100);
    }

    public static void setPerformanceStandDailyCost(ItemStack cost) {
        if (cost == null || cost.isEmpty()) {
            throw new IllegalArgumentException("Performance stand daily cost must not be empty");
        }
        int count = requireRange("performance stand daily cost count", cost.getCount(), 1,
                cost.getMaxStackSize());
        performanceStandDailyCostItem = cost.getItem();
        performanceStandDailyCostCount = count;
    }

    public static void resetPerformanceStandDailyCost() {
        performanceStandDailyCostItem = null;
        performanceStandDailyCostCount = 1;
    }

    public static int performanceStandDailyCostCount() {
        return performanceStandDailyCostCount;
    }

    public static boolean isPerformanceStandDailyCostItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item configuredItem = performanceStandDailyCostItem;
        return configuredItem == null
                ? stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON)
                : stack.is(configuredItem);
    }

    private static int requireRange(String name, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    name + " must be between " + minimum + " and " + maximum + ": " + value);
        }
        return value;
    }
}
