package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.ribbits_utilities.music.TriggeredRibbitMusic;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal;
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitGoHomeGoal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;

public class FishingPondRibbitEntity extends RibbitEntity {
    private static final long MARACA_HOLD_TICKS = 60;
    private static final double MARACA_RANGE = 8.0D;
    private static final double MUSIC_JOIN_RANGE = 3.0D;
    private static final EntityDataAccessor<Float> MUSIC_VOLUME =
            SynchedEntityData.defineId(FishingPondRibbitEntity.class, EntityDataSerializers.FLOAT);

    private final Map<UUID, Long> maracaHoldStarts = new HashMap<>();
    private TriggeredMusicGoal triggeredMusicGoal;
    private boolean musicRequested;
    private boolean musicGoalRunning;
    private boolean tradeInProgress;
    private boolean removingWithPond;
    private int musicGoalTicks;
    private int requestedPerformanceDurationTicks = RibbitsUtilitiesGameplayConfig.musicLoopTicks();
    private int requestedInstrumentSelection;
    private boolean performanceStandMember;

    public FishingPondRibbitEntity(EntityType<RibbitEntity> entityType, Level level) {
        super(entityType, level);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        setNoGravity(true);
        noPhysics = true;
        setInvulnerable(true);
        setPose(Pose.SITTING);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MUSIC_VOLUME, 1.0F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof RibbitPlayMusicGoal);
        triggeredMusicGoal = new TriggeredMusicGoal();
        goalSelector.addGoal(1, triggeredMusicGoal);
    }

    @Override
    public void reassessGoals() {
        super.reassessGoals();
        goalSelector.removeAllGoals(goal ->
                (goal instanceof RibbitPlayMusicGoal && goal != triggeredMusicGoal)
                        || goal instanceof RibbitGoHomeGoal);
    }

    @Override
    public void tick() {
        super.tick();
        if (getPose() != Pose.SITTING) {
            setPose(Pose.SITTING);
        }
        if (!level().isClientSide && level() instanceof ServerLevel serverLevel) {
            updateMusicTriggers(serverLevel);
        }
    }

    boolean isPlayingMusicSession() {
        return getPlayingInstrument();
    }

    boolean hasMusicSessionPendingOrPlaying() {
        return musicRequested || musicGoalRunning || getPlayingInstrument();
    }

    void setTradeInProgress(boolean tradeInProgress) {
        if (this.tradeInProgress == tradeInProgress) {
            return;
        }

        this.tradeInProgress = tradeInProgress;
        if (tradeInProgress) {
            musicRequested = false;
            maracaHoldStarts.clear();
            performanceStandMember = false;
            requestedPerformanceDurationTicks = RibbitsUtilitiesGameplayConfig.musicLoopTicks();
            requestedInstrumentSelection = 0;
            entityData.set(MUSIC_VOLUME, 1.0F);
            if (musicGoalRunning) {
                triggeredMusicGoal.stop();
            }
        }
    }

    public void forceJoinMusicFromPerformanceStand(
            PerformanceStandRibbitEntity performer, int loops, float volume, int instrumentSelection) {
        if (!isAlive() || !performer.isAlive()) {
            return;
        }

        boolean alreadyJoined = performanceStandMember && getMasterRibbit() == performer;
        if (!alreadyJoined) {
            triggeredMusicGoal.stop();
        }
        setTradeInProgress(false);
        requestedPerformanceDurationTicks = Math.max(1, Math.min(10, loops))
                * RibbitsUtilitiesGameplayConfig.musicLoopTicks();
        performanceStandMember = true;
        requestedInstrumentSelection = Math.floorMod(instrumentSelection, 5);
        entityData.set(MUSIC_VOLUME, Math.max(0.0F, Math.min(1.0F, volume)));
        setMasterRibbit(performer);
        if (!musicGoalRunning && !getPlayingInstrument()) {
            musicRequested = true;
        }
    }

    public float musicVolume() {
        return entityData.get(MUSIC_VOLUME);
    }

    public boolean isPerformanceStandMember() {
        return performanceStandMember;
    }

    public void updatePerformanceStandSettings(int loops, float volume, int instrumentSelection) {
        if (!performanceStandMember) {
            return;
        }
        requestedPerformanceDurationTicks = Math.max(1, Math.min(10, loops))
                * RibbitsUtilitiesGameplayConfig.musicLoopTicks();
        requestedInstrumentSelection = Math.floorMod(instrumentSelection, 5);
        entityData.set(MUSIC_VOLUME, Math.max(0.0F, Math.min(1.0F, volume)));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoAi(false);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
    }

    private void updateMusicTriggers(ServerLevel level) {
        if (tradeInProgress) {
            musicRequested = false;
            maracaHoldStarts.clear();
            return;
        }

        long gameTime = level.getGameTime();
        Set<UUID> usingMaracas = new HashSet<>();
        boolean maracaHeldLongEnough = false;
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(MARACA_RANGE))) {
            if (player.distanceToSqr(this) > MARACA_RANGE * MARACA_RANGE
                    || !RibbitsUtilities.isUsingMaraca(player)) {
                continue;
            }

            UUID playerId = player.getUUID();
            usingMaracas.add(playerId);
            long startTime = maracaHoldStarts.computeIfAbsent(playerId, ignored -> gameTime);
            if (gameTime - startTime >= MARACA_HOLD_TICKS) {
                maracaHeldLongEnough = true;
            }
        }
        maracaHoldStarts.keySet().retainAll(usingMaracas);

        if (musicRequested || musicGoalRunning || getPlayingInstrument()) {
            return;
        }

        RibbitEntity nearbyMaster = findNearbyMusicMaster(level);
        if (nearbyMaster != null) {
            setMasterRibbit(nearbyMaster);
            musicRequested = true;
        } else if (maracaHeldLongEnough) {
            setMasterRibbit(this);
            musicRequested = true;
        }
    }

    private RibbitEntity findNearbyMusicMaster(ServerLevel level) {
        for (RibbitEntity candidate : level.getEntitiesOfClass(
                RibbitEntity.class, getBoundingBox().inflate(MUSIC_JOIN_RANGE))) {
            if (candidate == this || !candidate.isAlive()) {
                continue;
            }

            RibbitEntity master = candidate.getMasterRibbit();
            if (master != null
                    && master != this
                    && master.isAlive()
                    && master.isMasterRibbit()
                    && master.getPlayingInstrument()
                    && !master.isBandFull()
                    && distanceToSqr(master) <= MUSIC_JOIN_RANGE * MUSIC_JOIN_RANGE) {
                return master;
            }
        }
        return null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        return player instanceof ServerPlayer serverPlayer
                && FishingPondStructure.openTradeSelection(this, serverPlayer)
                ? InteractionResult.SUCCESS
                : InteractionResult.PASS;
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        setDeltaMovement(Vec3.ZERO);
    }

    private final class TriggeredMusicGoal extends RibbitPlayMusicGoal {
        private TriggeredMusicGoal() {
            super(
                FishingPondRibbitEntity.this,
                1.0D,
                RibbitsUtilitiesGameplayConfig.musicLoopTicks(),
                RibbitsUtilitiesGameplayConfig.musicLoopTicks() + 1);
        }

        @Override
        public boolean canUse() {
            return !tradeInProgress
                    && musicRequested
                    && (super.canUse() || (isAlive() && !isNoAi()));
        }

        @Override
        public boolean canContinueToUse() {
            return musicGoalRunning
                    && !tradeInProgress
                    && musicGoalTicks < requestedPerformanceDurationTicks
                    && super.canContinueToUse();
        }

        @Override
        public void start() {
            RibbitEntity master = getMasterRibbit();
            boolean pendingStandMaster = master instanceof PerformanceStandRibbitEntity performer
                    && performer.hasPendingOrPlayingMusic();
            boolean forcedStandMember = performanceStandMember
                    && master instanceof PerformanceStandRibbitEntity;
            if (master != null && master != FishingPondRibbitEntity.this
                    && (!master.isAlive()
                            || (!master.getPlayingInstrument() && !pendingStandMaster)
                            || (!forcedStandMember && master.isBandFull()))) {
                setMasterRibbit(FishingPondRibbitEntity.this);
            }
            musicRequested = false;
            musicGoalTicks = 0;
            super.start();
            musicGoalRunning = TriggeredRibbitMusic.start(
                    FishingPondRibbitEntity.this, requestedInstrumentSelection);
            if (!musicGoalRunning) {
                super.stop();
            }
        }

        @Override
        public void tick() {
            if (getPlayingInstrument()) {
                musicGoalTicks++;
            }
        }

        @Override
        public void stop() {
            if (musicGoalRunning || getPlayingInstrument()) {
                super.stop();
            }
            musicRequested = false;
            musicGoalRunning = false;
            musicGoalTicks = 0;
            requestedPerformanceDurationTicks = RibbitsUtilitiesGameplayConfig.musicLoopTicks();
            requestedInstrumentSelection = 0;
            performanceStandMember = false;
            entityData.set(MUSIC_VOLUME, 1.0F);
        }
    }

    void discardForPondRemoval() {
        removingWithPond = true;
        discard();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason == Entity.RemovalReason.KILLED) {
            return;
        }

        if (triggeredMusicGoal != null) {
            triggeredMusicGoal.stop();
        }
        if (!removingWithPond
                && reason != Entity.RemovalReason.UNLOADED_TO_CHUNK
                && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            removingWithPond = true;
            FishingPondStructure.onPondFishermanRemoved(this);
        }

        super.remove(reason);
    }
}
