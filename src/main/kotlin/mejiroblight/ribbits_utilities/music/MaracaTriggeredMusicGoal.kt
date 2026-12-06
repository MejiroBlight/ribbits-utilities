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
    private var requestedMasterRequired = false

    fun requestMusic(master: RibbitEntity? = null) {
        if (ribbit.playingInstrument) return
        if (master != null && master !== ribbit) {
            if (!master.isAlive || !master.playingInstrument || master.isBandFull) return
            ribbit.setMasterRibbit(master)
            requestedMasterRequired = true
        } else {
            ribbit.setMasterRibbit(ribbit)
            requestedMasterRequired = false
        }
        musicRequested = true
    }

    override fun canUse(): Boolean {
        if (!musicRequested ||
            !ribbit.isAlive ||
            ribbit.isNoAi ||
            ribbit.isUmbrellaFalling ||
            ribbit.isDeadOrDying
        ) return false
        if (requestedMasterRequired) {
            val master = ribbit.masterRibbit
            if (master == null || master === ribbit ||
                !master.isAlive || !master.playingInstrument || master.isBandFull
            ) {
                musicRequested = false
                requestedMasterRequired = false
                return false
            }
        }
        return true
    }

    override fun canContinueToUse(): Boolean =
        musicSessionStarted && ribbit.playingInstrument && super.canContinueToUse()

    override fun start() {
        val master = ribbit.masterRibbit
        if (!requestedMasterRequired &&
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
        requestedMasterRequired = false
    }
}
