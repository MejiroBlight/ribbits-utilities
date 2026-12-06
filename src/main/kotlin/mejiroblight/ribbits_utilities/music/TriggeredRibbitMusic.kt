package mejiroblight.ribbits_utilities.music

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import com.yungnickyoung.minecraft.ribbits.module.RibbitInstrumentModule
import com.yungnickyoung.minecraft.ribbits.services.Services
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity
import net.minecraft.server.level.ServerLevel

object TriggeredRibbitMusic {
    @JvmStatic
    fun start(ribbit: RibbitEntity): Boolean {
        val serverLevel = ribbit.level() as? ServerLevel
        if (serverLevel == null || !ribbit.isAlive) return false

        var master = ribbit.masterRibbit
        val forcedStandMember =
            ribbit is FishingPondRibbitEntity &&
                ribbit.isPerformanceStandMember() &&
                master is PerformanceStandRibbitEntity
        if (master == null || !master.isAlive || (!forcedStandMember && master.isBandFull)) {
            ribbit.setMasterRibbit(ribbit)
            master = ribbit
        }

        val instrument = RibbitInstrumentModule.getRandomInstrument(
            if (forcedStandMember) emptySet() else master.bandMembers
        ) ?: return false

        ribbit.navigation.stop()
        ribbit.setInstrument(instrument)
        master.addBandMember(ribbit.ribbitData.instrument)
        ribbit.setPlayingInstrument(true)
        ribbit.setTicksPlayingMusic(0)
        Services.PLATFORM.onRibbitStartMusicGoal(serverLevel, ribbit, master)
        master.addRibbitToPlayingMusic(ribbit)
        return true
    }
}
