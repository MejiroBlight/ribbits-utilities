package mejiroblight.ribbits_utilities.music;

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;
import com.yungnickyoung.minecraft.ribbits.module.RibbitInstrumentModule;
import com.yungnickyoung.minecraft.ribbits.services.Services;

import java.util.Set;

import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity;

import net.minecraft.server.level.ServerLevel;

public final class TriggeredRibbitMusic {
    private TriggeredRibbitMusic() {
    }

    public static boolean start(RibbitEntity ribbit) {
        if (!(ribbit.level() instanceof ServerLevel serverLevel) || !ribbit.isAlive()) {
            return false;
        }

        RibbitEntity master = ribbit.getMasterRibbit();
        boolean forcedStandMember = ribbit instanceof FishingPondRibbitEntity pond
                && pond.isPerformanceStandMember()
                && master instanceof PerformanceStandRibbitEntity;
        if (master == null || !master.isAlive() || (!forcedStandMember && master.isBandFull())) {
            ribbit.setMasterRibbit(ribbit);
            master = ribbit;
        }

        var instrument = RibbitInstrumentModule.getRandomInstrument(
                forcedStandMember ? Set.of() : master.getBandMembers());
        if (instrument == null) {
            return false;
        }

        ribbit.getNavigation().stop();
        ribbit.setInstrument(instrument);
        master.addBandMember(ribbit.getRibbitData().getInstrument());
        ribbit.setPlayingInstrument(true);
        ribbit.setTicksPlayingMusic(0);
        Services.PLATFORM.onRibbitStartMusicGoal(serverLevel, ribbit, master);
        master.addRibbitToPlayingMusic(ribbit);
        return true;
    }
}
