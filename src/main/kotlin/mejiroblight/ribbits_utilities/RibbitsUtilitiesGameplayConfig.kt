package mejiroblight.ribbits_utilities

object RibbitsUtilitiesGameplayConfig {
    @Volatile
    private var musicLoopTicksValue = 886

    @Volatile
    private var fishingIntervalTicksValue = 20 * 60

    @JvmStatic
    fun musicLoopTicks(): Int = musicLoopTicksValue

    @JvmStatic
    fun setMusicLoopTicks(value: Int) {
        musicLoopTicksValue = requireRange("music loop ticks", value, 1, Short.MAX_VALUE.toInt())
    }

    @JvmStatic
    fun fishingIntervalTicks(): Int = fishingIntervalTicksValue

    @JvmStatic
    fun setFishingIntervalTicks(value: Int) {
        fishingIntervalTicksValue = requireRange("fishing interval ticks", value, 1, 1_000_000)
    }

    private fun requireRange(name: String, value: Int, minimum: Int, maximum: Int): Int {
        require(value in minimum..maximum) {
            "$name must be between $minimum and $maximum: $value"
        }
        return value
    }
}
