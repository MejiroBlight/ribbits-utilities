package mejiroblight.ribbits_utilities.music;

import com.yungnickyoung.minecraft.ribbits.data.RibbitInstrument;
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
        return start(ribbit, 0);
    }

    public static boolean start(RibbitEntity ribbit, int instrumentSelection) {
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

        RibbitInstrument instrument = instrumentForSelection(instrumentSelection);
        if (instrument == null) {
            instrument = RibbitInstrumentModule.getRandomInstrument(
                    forcedStandMember ? Set.of() : master.getBandMembers());
        }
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

    private static RibbitInstrument instrumentForSelection(int selection) {
        return switch (selection) {
            case 1 -> RibbitInstrumentModule.BASS;
            case 2 -> RibbitInstrumentModule.BONGO;
            case 3 -> RibbitInstrumentModule.FLUTE;
            case 4 -> RibbitInstrumentModule.GUITAR;
            default -> null;
        };
    }
}
