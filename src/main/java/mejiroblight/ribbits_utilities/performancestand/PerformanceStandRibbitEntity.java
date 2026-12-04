package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.music.TriggeredRibbitMusic;
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitGoHomeGoal;
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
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

public class PerformanceStandRibbitEntity extends RibbitEntity {
    private static final EntityDataAccessor<Float> MUSIC_VOLUME =
            SynchedEntityData.defineId(PerformanceStandRibbitEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AMBIENT_VOLUME =
            SynchedEntityData.defineId(PerformanceStandRibbitEntity.class, EntityDataSerializers.FLOAT);

    private BlockPos barrelPos;
    private boolean musicRequested;
    private boolean musicGoalRunning;
    private boolean removingWithStand;
    private int musicGoalTicks;
    private int performanceLoops = 1;
    private int instrumentSelection;

    public PerformanceStandRibbitEntity(EntityType<RibbitEntity> entityType, Level level) {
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
        builder.define(AMBIENT_VOLUME, 1.0F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof RibbitPlayMusicGoal);
        goalSelector.addGoal(1, new StandMusicGoal());
    }

    @Override
    public void reassessGoals() {
        super.reassessGoals();
        goalSelector.removeAllGoals(goal ->
                goal instanceof RibbitPlayMusicGoal || goal instanceof RibbitGoHomeGoal);
        goalSelector.addGoal(1, new StandMusicGoal());
    }

    @Override
    public void tick() {
        super.tick();
        if (getPose() != Pose.SITTING) {
            setPose(Pose.SITTING);
        }
    }

    void setStationBarrelPos(BlockPos pos) {
        barrelPos = pos.immutable();
    }

    BlockPos stationBarrelPos() {
        return barrelPos;
    }

    void startPerformance(int loops, float volume, float ambientVolume, int instrumentSelection) {
        if (musicGoalRunning || !isAlive()) {
            return;
        }
        updatePerformanceSettings(loops, volume, ambientVolume, instrumentSelection);
        setMasterRibbit(this);
        musicRequested = true;
    }

    void updatePerformanceSettings(int loops, float volume, float ambientVolume, int instrumentSelection) {
        performanceLoops = Math.max(1, Math.min(10, loops));
        entityData.set(MUSIC_VOLUME, Math.max(0.0F, Math.min(1.0F, volume)));
        entityData.set(AMBIENT_VOLUME, Math.max(0.0F, Math.min(1.0F, ambientVolume)));
        this.instrumentSelection = Math.floorMod(instrumentSelection, 5);
    }

    public float musicVolume() {
        return entityData.get(MUSIC_VOLUME);
    }

    public float ambientVolume() {
        return entityData.get(AMBIENT_VOLUME);
    }

    boolean isPlayingMusicSession() {
        return getPlayingInstrument();
    }

    public boolean hasPendingOrPlayingMusic() {
        return musicRequested || musicGoalRunning || getPlayingInstrument();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (barrelPos != null) {
            tag.putLong("stand_barrel_pos", barrelPos.asLong());
        }
        tag.putInt("performance_loops", performanceLoops);
        tag.putFloat("music_volume", musicVolume());
        tag.putFloat("ambient_volume", ambientVolume());
        tag.putInt("instrument_selection", instrumentSelection);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoAi(false);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        if (tag.contains("stand_barrel_pos")) {
            barrelPos = BlockPos.of(tag.getLong("stand_barrel_pos"));
        }
        if (tag.contains("performance_loops")) {
            performanceLoops = Math.max(1, Math.min(10, tag.getInt("performance_loops")));
        }
        float volume = tag.contains("music_volume") ? tag.getFloat("music_volume") : 1.0F;
        entityData.set(MUSIC_VOLUME, Math.max(0.0F, Math.min(1.0F, volume)));
        float ambient = tag.contains("ambient_volume") ? tag.getFloat("ambient_volume") : 1.0F;
        entityData.set(AMBIENT_VOLUME, Math.max(0.0F, Math.min(1.0F, ambient)));
        instrumentSelection = Math.floorMod(tag.getInt("instrument_selection"), 5);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        return player instanceof ServerPlayer serverPlayer
                && PerformanceStandStructure.openSettings(this, serverPlayer)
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

    void discardForStandRemoval() {
        removingWithStand = true;
        discard();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason == Entity.RemovalReason.KILLED
                || reason == Entity.RemovalReason.UNLOADED_TO_CHUNK
                || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            super.remove(reason);
            return;
        }
        if (!removingWithStand) {
            removingWithStand = true;
            PerformanceStandStructure.onStandRibbitRemoved(this);
        }
        super.remove(reason);
    }

    private final class StandMusicGoal extends RibbitPlayMusicGoal {
        private StandMusicGoal() {
            super(PerformanceStandRibbitEntity.this, 1.0D, 240, 241);
        }

        @Override
        public boolean canUse() {
            return musicRequested && (super.canUse() || (isAlive() && !isNoAi()));
        }

        @Override
        public boolean canContinueToUse() {
            return musicGoalRunning
                    && musicGoalTicks < performanceLoops * RibbitsUtilitiesGameplayConfig.musicLoopTicks()
                    && super.canContinueToUse();
        }

        @Override
        public void start() {
            RibbitEntity master = getMasterRibbit();
            if (master != null && master != PerformanceStandRibbitEntity.this
                    && (!master.isAlive() || !master.getPlayingInstrument() || master.isBandFull())) {
                setMasterRibbit(PerformanceStandRibbitEntity.this);
            }
            musicRequested = false;
            musicGoalTicks = 0;
            super.start();
            musicGoalRunning = TriggeredRibbitMusic.start(
                    PerformanceStandRibbitEntity.this, instrumentSelection);
            if (!musicGoalRunning) {
                super.stop();
            }
        }

        @Override
        public void tick() {
            if (!isInWater()) {
                super.tick();
            }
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
        }
    }
}
