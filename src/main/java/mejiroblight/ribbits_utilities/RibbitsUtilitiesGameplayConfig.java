package mejiroblight.ribbits_utilities;

public final class RibbitsUtilitiesGameplayConfig {
    private static volatile int musicLoopTicks = 886;
    private static volatile int fishingIntervalTicks = 20 * 60;

    private RibbitsUtilitiesGameplayConfig() {
    }

    public static int musicLoopTicks() {
        return musicLoopTicks;
    }

    public static void setMusicLoopTicks(int value) {
        musicLoopTicks = requireRange("music loop ticks", value, 1, Short.MAX_VALUE);
    }

    public static int fishingIntervalTicks() {
        return fishingIntervalTicks;
    }

    public static void setFishingIntervalTicks(int value) {
        fishingIntervalTicks = requireRange("fishing interval ticks", value, 1, 1_000_000);
    }

    private static int requireRange(String name, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    name + " must be between " + minimum + " and " + maximum + ": " + value);
        }
        return value;
    }
}
