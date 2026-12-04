package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class PerformanceStandBlockEntity extends BlockEntity {
    public static final int PERFORMANCE_RANGE = 16;
    private static final int DEFAULT_LOOPS = 1;
    private static final int DEFAULT_VOLUME_PERCENT = 100;
    private static final int DEFAULT_AMBIENT_VOLUME_PERCENT = 100;
    private static final int DEFAULT_SCHEDULED_TIME = 6000;

    private BlockPos anchor;
    private int rotation;
    private BlockState originalNoteState;
    private CompoundTag originalNoteData;
    private UUID ribbitUuid;
    private long lastScheduleDay = Long.MIN_VALUE;
    private int performanceLoops = DEFAULT_LOOPS;
    private int volumePercent = DEFAULT_VOLUME_PERCENT;
    private int ambientVolumePercent = DEFAULT_AMBIENT_VOLUME_PERCENT;
    private int scheduledTime = DEFAULT_SCHEDULED_TIME;
    private boolean scheduleEnabled;

    public PerformanceStandBlockEntity(BlockPos pos, BlockState state) {
        super(RibbitsUtilities.PERFORMANCE_STAND_BLOCK_ENTITY.get(), pos, state);
    }

    void configure(
            BlockPos anchor,
            int rotation,
            BlockState originalNoteState,
            CompoundTag originalNoteData,
            UUID ribbitUuid) {
        this.anchor = anchor.immutable();
        this.rotation = rotation;
        this.originalNoteState = originalNoteState;
        this.originalNoteData = originalNoteData == null ? null : originalNoteData.copy();
        this.ribbitUuid = ribbitUuid;
        setChanged();
    }

    boolean matchesStructure(BlockPos anchor, int rotation) {
        return this.anchor != null
                && this.anchor.equals(anchor)
                && this.rotation == rotation
                && ribbitUuid != null
                && originalNoteState != null;
    }

    BlockPos anchor() {
        return anchor;
    }

    int rotation() {
        return rotation;
    }

    UUID ribbitUuid() {
        return ribbitUuid;
    }

    BlockState originalNoteState() {
        return originalNoteState;
    }

    CompoundTag originalNoteData() {
        return originalNoteData == null ? null : originalNoteData.copy();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, PerformanceStandBlockEntity stand) {
        if (!(level instanceof ServerLevel serverLevel) || stand.anchor == null) {
            return;
        }

        PerformanceStandStructure.track(level, stand.anchor, stand.rotation);

        stand.syncPerformerSettings(serverLevel);
        stand.checkScheduledPerformance(serverLevel);
        if (serverLevel.getGameTime() % 20 == 0) {
            stand.inviteNearbyPonds(serverLevel);
        }
    }

    private void checkScheduledPerformance(ServerLevel serverLevel) {
        if (!scheduleEnabled) {
            return;
        }
        long day = Math.floorDiv(serverLevel.getDayTime(), 24_000L);
        int time = (int) Math.floorMod(serverLevel.getDayTime(), 24_000L);
        if (time == scheduledTime && lastScheduleDay != day) {
            lastScheduleDay = day;
            requestPerformance();
            setChanged();
        }
    }

    void inviteNearbyPonds(ServerLevel serverLevel) {
        if (ribbitUuid == null
                || !(serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer)) {
            return;
        }
        if (!performer.isPlayingMusicSession()) {
            return;
        }
        AABB range = new AABB(anchor).inflate(PERFORMANCE_RANGE);
        for (FishingPondRibbitEntity ribbit : serverLevel.getEntitiesOfClass(
                FishingPondRibbitEntity.class,
                range,
                entity -> entity.distanceToSqr(
                        anchor.getX() + 0.5D, anchor.getY() + 0.5D, anchor.getZ() + 0.5D)
                        <= (double) PERFORMANCE_RANGE * PERFORMANCE_RANGE)) {
            ribbit.forceJoinMusicFromPerformanceStand(performer, performanceLoops, volumePercent / 100.0F);
        }
    }

    boolean requestPerformance() {
        if (!(level instanceof ServerLevel serverLevel)
                || ribbitUuid == null
                || !(serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer)
                || performer.hasPendingOrPlayingMusic()) {
            return false;
        }

        performer.startPerformance(
                performanceLoops,
                volumePercent / 100.0F,
                ambientVolumePercent / 100.0F);
        serverLevel.sendParticles(
                ParticleTypes.NOTE,
                anchor.getX() + 0.5D, anchor.getY() + 1.4D, anchor.getZ() + 0.5D,
                6, 0.35D, 0.2D, 0.35D, 0.0D);
        setChanged();
        return true;
    }

    int settingsValue(int index) {
        return switch (index) {
            case 0 -> volumePercent;
            case 1 -> performanceLoops;
            case 2 -> scheduleEnabled ? 1 : 0;
            case 3 -> scheduledTime;
            case 4 -> ambientVolumePercent;
            default -> 0;
        };
    }

    void changeSetting(int action) {
        switch (action) {
            case 0 -> volumePercent = Math.max(0, volumePercent - 10);
            case 1 -> volumePercent = Math.min(100, volumePercent + 10);
            case 2 -> performanceLoops = Math.max(1, performanceLoops - 1);
            case 3 -> performanceLoops = Math.min(10, performanceLoops + 1);
            case 4 -> scheduleEnabled = !scheduleEnabled;
            case 5 -> scheduledTime = Math.floorMod(scheduledTime - 100, 24_000);
            case 6 -> scheduledTime = Math.floorMod(scheduledTime + 100, 24_000);
            case 7 -> ambientVolumePercent = Math.max(0, ambientVolumePercent - 10);
            case 8 -> ambientVolumePercent = Math.min(100, ambientVolumePercent + 10);
            default -> {
            }
        }
        updateActivePerformanceSettings();
        setChanged();
    }

    private void updateActivePerformanceSettings() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        float volume = volumePercent / 100.0F;
        float ambientVolume = ambientVolumePercent / 100.0F;
        if (ribbitUuid != null
                && serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer) {
            performer.updatePerformanceSettings(performanceLoops, volume, ambientVolume);
        }
        inviteNearbyPonds(serverLevel);
    }

    private void syncPerformerSettings(ServerLevel serverLevel) {
        if (ribbitUuid != null
                && serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer) {
            performer.updatePerformanceSettings(
                    performanceLoops, volumePercent / 100.0F, ambientVolumePercent / 100.0F);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (anchor != null) {
            tag.put("anchor", NbtUtils.writeBlockPos(anchor));
            tag.putInt("rotation", rotation);
        }
        if (originalNoteState != null) {
            tag.put("original_note_state", NbtUtils.writeBlockState(originalNoteState));
        }
        if (originalNoteData != null) {
            tag.put("original_note_data", originalNoteData.copy());
        }
        if (ribbitUuid != null) {
            tag.putUUID("ribbit_uuid", ribbitUuid);
        }
        tag.putLong("last_schedule_day", lastScheduleDay);
        tag.putInt("performance_loops", performanceLoops);
        tag.putInt("volume_percent", volumePercent);
        tag.putInt("ambient_volume_percent", ambientVolumePercent);
        tag.putInt("scheduled_time", scheduledTime);
        tag.putBoolean("schedule_enabled", scheduleEnabled);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null);
        rotation = Math.floorMod(tag.getInt("rotation"), 4);
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        if (tag.contains("original_note_state")) {
            originalNoteState = NbtUtils.readBlockState(blocks, tag.getCompound("original_note_state"));
        }
        originalNoteData = tag.contains("original_note_data")
                ? tag.getCompound("original_note_data").copy()
                : null;
        ribbitUuid = tag.hasUUID("ribbit_uuid") ? tag.getUUID("ribbit_uuid") : null;
        lastScheduleDay = tag.contains("last_schedule_day")
                ? tag.getLong("last_schedule_day")
                : Long.MIN_VALUE;
        performanceLoops = tag.contains("performance_loops")
                ? Math.max(1, Math.min(10, tag.getInt("performance_loops")))
                : DEFAULT_LOOPS;
        volumePercent = tag.contains("volume_percent")
                ? Math.max(0, Math.min(100, tag.getInt("volume_percent")))
                : DEFAULT_VOLUME_PERCENT;
        ambientVolumePercent = tag.contains("ambient_volume_percent")
                ? Math.max(0, Math.min(100, tag.getInt("ambient_volume_percent")))
                : DEFAULT_AMBIENT_VOLUME_PERCENT;
        scheduledTime = tag.contains("scheduled_time")
                ? Math.floorMod(tag.getInt("scheduled_time"), 24_000)
                : DEFAULT_SCHEDULED_TIME;
        scheduleEnabled = tag.getBoolean("schedule_enabled");
    }
}
