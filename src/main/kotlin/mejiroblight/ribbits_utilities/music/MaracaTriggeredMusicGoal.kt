package mejiroblight.ribbits_utilities.music

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig

class MaracaTriggeredMusicGoal(private val ribbit: RibbitEntity) : RibbitPlayMusicGoal(
    ribbit,
    1.0,
    RibbitsUtilitiesGameplayConfig.musicLoopTicks(),
    RibbitsUtilitiesGameplayConfig.musicLoopTicks() + 1
) {
    private var musicRequested = false
    private var musicSessionStarted = false

    fun requestMusic() {
        if (!ribbit.playingInstrument) {
            musicRequested = true
        }
    }

    override fun canUse(): Boolean =
        musicRequested && (super.canUse() || (ribbit.isAlive && !ribbit.isNoAi))

    override fun canContinueToUse(): Boolean =
        musicSessionStarted && ribbit.playingInstrument && super.canContinueToUse()

    override fun start() {
        val master = ribbit.masterRibbit
        if (
            master != null && master !== ribbit &&
            (!master.isAlive || !master.playingInstrument || master.isBandFull)
        ) {
            ribbit.setMasterRibbit(ribbit)
        }
        musicRequested = false
        super.start()
        musicSessionStarted = TriggeredRibbitMusic.start(ribbit)
        if (!musicSessionStarted) super.stop()
    }

    override fun tick() {
        if (!ribbit.isInWater) super.tick()
    }

    override fun stop() {
        if (musicSessionStarted || ribbit.playingInstrument) super.stop()
        musicSessionStarted = false
        musicRequested = false
    }
}
