package mejiroblight.ribbits_utilities.music;

import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal;

public final class MaracaTriggeredMusicGoal extends RibbitPlayMusicGoal {
    private final RibbitEntity ribbit;
    private boolean musicRequested;
    private boolean musicSessionStarted;

    public MaracaTriggeredMusicGoal(RibbitEntity ribbit) {
        super(
                ribbit,
                1.0D,
                RibbitsUtilitiesGameplayConfig.musicLoopTicks(),
                RibbitsUtilitiesGameplayConfig.musicLoopTicks() + 1);
        this.ribbit = ribbit;
    }

    public void requestMusic() {
        if (!ribbit.getPlayingInstrument()) {
            musicRequested = true;
        }
    }

    @Override
    public boolean canUse() {
        return musicRequested
                && (super.canUse() || (ribbit.isAlive() && !ribbit.isNoAi()));
    }

    @Override
    public boolean canContinueToUse() {
        return musicSessionStarted && ribbit.getPlayingInstrument() && super.canContinueToUse();
    }

    @Override
    public void start() {
        RibbitEntity master = ribbit.getMasterRibbit();
        if (master != null && master != ribbit
                && (!master.isAlive() || !master.getPlayingInstrument() || master.isBandFull())) {
            ribbit.setMasterRibbit(ribbit);
        }
        musicRequested = false;
        super.start();
        musicSessionStarted = TriggeredRibbitMusic.start(ribbit);
        if (!musicSessionStarted) {
            super.stop();
        }
    }

    @Override
    public void tick() {
        if (!ribbit.isInWater()) {
            super.tick();
        }
    }

    @Override
    public void stop() {
        if (musicSessionStarted || ribbit.getPlayingInstrument()) {
            super.stop();
        }
        musicSessionStarted = false;
        musicRequested = false;
    }
}
