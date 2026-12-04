package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondMarkerBlockEntity;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class PerformanceStandBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int MONITOR_RANGE = 16;
    private static final int[] FUEL_SLOT = {0};
    private static final int DEFAULT_LOOPS = 1;
    private static final int DEFAULT_VOLUME_PERCENT = 100;
    private static final int DEFAULT_AMBIENT_VOLUME_PERCENT = 100;
    private static final int DEFAULT_SCHEDULED_TIME = 6000;

    private BlockPos anchor;
    private int rotation;
    private BlockState originalBarrelState;
    private BlockState originalNoteState;
    private CompoundTag originalBarrelData;
    private CompoundTag originalNoteData;
    private UUID ribbitUuid;
    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private List<MonitorStatus> monitoredPonds = List.of();
    private long fuelAttemptDay = Long.MIN_VALUE;
    private long fueledDay = Long.MIN_VALUE;
    private long lastScheduleDay = Long.MIN_VALUE;
    private long maracaHoldStart = Long.MIN_VALUE;
    private int performanceLoops = DEFAULT_LOOPS;
    private int volumePercent = DEFAULT_VOLUME_PERCENT;
    private int ambientVolumePercent = DEFAULT_AMBIENT_VOLUME_PERCENT;
    private int defaultPondInstrumentSelection;
    private int performerInstrumentSelection;
    private int scheduledTime = DEFAULT_SCHEDULED_TIME;
    private int monitorRefreshTicks;
    private int selectedMonitorIndex;
    private boolean scheduleEnabled;
    private boolean redstoneWasPowered;
    private final Map<BlockPos, Integer> pondInstrumentSelections = new HashMap<>();

    public PerformanceStandBlockEntity(BlockPos pos, BlockState state) {
        super(RibbitsUtilities.PERFORMANCE_STAND_BLOCK_ENTITY.get(), pos, state);
    }

    void configure(
            BlockPos anchor,
            int rotation,
            BlockState originalBarrelState,
            CompoundTag originalBarrelData,
            BlockState originalNoteState,
            CompoundTag originalNoteData,
            UUID ribbitUuid) {
        this.anchor = anchor.immutable();
        this.rotation = rotation;
        this.originalBarrelState = originalBarrelState;
        this.originalBarrelData = originalBarrelData.copy();
        this.originalNoteState = originalNoteState;
        this.originalNoteData = originalNoteData == null ? null : originalNoteData.copy();
        this.ribbitUuid = ribbitUuid;
        this.redstoneWasPowered = level != null && level.hasNeighborSignal(
                PerformanceStandStructure.getNotePosition(anchor, rotation));
        setChanged();
    }

    boolean matchesStructure(BlockPos anchor, int rotation) {
        return this.anchor != null
                && this.anchor.equals(anchor)
                && this.rotation == rotation
                && ribbitUuid != null
                && originalBarrelState != null
                && originalNoteState != null
                && originalBarrelData != null;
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

    BlockState originalBarrelState() {
        return originalBarrelState;
    }

    BlockState originalNoteState() {
        return originalNoteState;
    }

    CompoundTag originalBarrelData() {
        return originalBarrelData == null ? null : originalBarrelData.copy();
    }

    CompoundTag originalNoteData() {
        return originalNoteData == null ? null : originalNoteData.copy();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, PerformanceStandBlockEntity stand) {
        if (!(level instanceof ServerLevel serverLevel) || stand.anchor == null) {
            return;
        }

        if (!PerformanceStandStructure.isStructureIntact(level, stand.anchor, stand.rotation)) {
            PerformanceStandStructure.invalidate(level, stand.anchor, stand.rotation);
            return;
        }

        stand.syncPerformerSettings(serverLevel);
        stand.ensureDailyFuel();
        stand.updateRedstoneTrigger();
        stand.updateMaracaTrigger(serverLevel);
        stand.checkScheduledPerformance(serverLevel);
        stand.inviteMonitoredPonds(serverLevel);
        if (++stand.monitorRefreshTicks >= 20) {
            stand.monitorRefreshTicks = 0;
            stand.refreshMonitoredPonds(serverLevel);
            stand.checkUnmotivatedPonds();
        }
    }

    private void ensureDailyFuel() {
        if (level == null) {
            return;
        }
        long day = Math.floorDiv(level.getDayTime(), 24_000L);
        if (fuelAttemptDay == day) {
            return;
        }
        fuelAttemptDay = day;
        fueledDay = Long.MIN_VALUE;
        consumeDailyCost(day);
    }

    private boolean consumeDailyCost(long day) {
        ItemStack fuel = items.get(0);
        int costCount = RibbitsUtilitiesGameplayConfig.performanceStandDailyCostCount();
        if (!isDailyCostItem(fuel) || fuel.getCount() < costCount) {
            return false;
        }
        fuel.shrink(costCount);
        if (fuel.isEmpty()) {
            items.set(0, ItemStack.EMPTY);
        }
        fueledDay = day;
        setChanged();
        return true;
    }

    private boolean hasFuelToday() {
        return level != null && fueledDay == Math.floorDiv(level.getDayTime(), 24_000L);
    }

    private void updateRedstoneTrigger() {
        BlockPos notePos = PerformanceStandStructure.getNotePosition(anchor, rotation);
        boolean powered = level.hasNeighborSignal(notePos);
        if (powered && !redstoneWasPowered) {
            requestPerformance();
        }
        redstoneWasPowered = powered;
    }

    private void updateMaracaTrigger(ServerLevel serverLevel) {
        long gameTime = serverLevel.getGameTime();
        boolean usingMaraca = serverLevel.getEntitiesOfClass(
                        Player.class, new AABB(anchor).inflate(8.0D),
                        player -> player.distanceToSqr(
                                anchor.getX() + 0.5D, anchor.getY() + 0.5D, anchor.getZ() + 0.5D) <= 64.0D
                                && RibbitsUtilities.isUsingMaraca(player))
                .size() > 0;
        if (!usingMaraca) {
            maracaHoldStart = Long.MIN_VALUE;
            return;
        }
        if (maracaHoldStart == Long.MAX_VALUE) {
            return;
        }
        if (maracaHoldStart == Long.MIN_VALUE) {
            maracaHoldStart = gameTime;
        }
        if (gameTime - maracaHoldStart >= 60) {
            requestPerformance();
            maracaHoldStart = Long.MAX_VALUE;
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

    private void checkUnmotivatedPonds() {
        if (monitoredPonds.stream().noneMatch(status -> status.motivation() <= 0)) {
            return;
        }
        requestPerformance();
    }

    private void inviteMonitoredPonds(ServerLevel serverLevel) {
        if (ribbitUuid == null
                || !(serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer)) {
            return;
        }
        if (!performer.isPlayingMusicSession()) {
            return;
        }
        for (MonitorStatus status : monitoredPonds) {
            if (serverLevel.getEntity(status.ribbitUuid()) instanceof FishingPondRibbitEntity ribbit) {
                ribbit.forceJoinMusicFromPerformanceStand(
                        performer,
                        performanceLoops,
                        volumePercent / 100.0F,
                        pondInstrumentSelection(status.position()));
            }
        }
    }

    private void refreshMonitoredPonds(ServerLevel serverLevel) {
        AABB range = new AABB(anchor).inflate(MONITOR_RANGE);
        List<MonitorStatus> statuses = new ArrayList<>();
        for (FishingPondRibbitEntity ribbit : serverLevel.getEntitiesOfClass(
                FishingPondRibbitEntity.class,
                range,
                entity -> entity.distanceToSqr(
                        anchor.getX() + 0.5D, anchor.getY() + 0.5D, anchor.getZ() + 0.5D)
                        <= (double) MONITOR_RANGE * MONITOR_RANGE)) {
            FishingPondMarkerBlockEntity marker = FishingPondStructure.findMarker(ribbit);
            if (marker != null) {
                statuses.add(new MonitorStatus(
                        marker.getBlockPos().immutable(), marker.motivation(), ribbit.getUUID()));
            }
        }
        statuses.sort(Comparator.comparingInt((MonitorStatus status) -> status.position().getX())
                .thenComparingInt(status -> status.position().getY())
                .thenComparingInt(status -> status.position().getZ()));
        monitoredPonds = List.copyOf(statuses);
        selectedMonitorIndex = monitoredPonds.isEmpty()
                ? 0
                : Math.floorMod(selectedMonitorIndex, monitoredPonds.size());
    }

    boolean requestPerformance() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        ensureDailyFuel();
        if (!hasFuelToday() || ribbitUuid == null
                || !(serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer)
                || performer.hasPendingOrPlayingMusic()) {
            return false;
        }

        refreshMonitoredPonds(serverLevel);
        performer.startPerformance(
                performanceLoops,
                volumePercent / 100.0F,
                ambientVolumePercent / 100.0F,
                performerInstrumentSelection);
        serverLevel.sendParticles(
                ParticleTypes.NOTE,
                anchor.getX() + 0.5D, anchor.getY() + 1.4D, anchor.getZ() + 0.5D,
                6, 0.35D, 0.2D, 0.35D, 0.0D);
        setChanged();
        return true;
    }

    int settingsValue(int index, int selectedIndex) {
        MonitorStatus selected = monitoredPonds.isEmpty()
                ? null
                : monitoredPonds.get(Math.floorMod(selectedIndex, monitoredPonds.size()));
        return switch (index) {
            case 0 -> monitoredPonds.size();
            case 1 -> monitoredPonds.isEmpty() ? 0 : Math.floorMod(selectedIndex, monitoredPonds.size());
            case 2 -> selected == null ? 0 : selected.position().getX() - anchor.getX();
            case 3 -> selected == null ? 0 : selected.position().getY() - anchor.getY();
            case 4 -> selected == null ? 0 : selected.position().getZ() - anchor.getZ();
            case 5 -> selected == null ? 0 : selected.motivation();
            case 6 -> volumePercent;
            case 7 -> performanceLoops;
            case 8 -> scheduleEnabled ? 1 : 0;
            case 9 -> scheduledTime;
            case 10 -> hasFuelToday() ? 1 : 0;
            case 11 -> isPerformanceActive() ? 1 : 0;
            case 12 -> ambientVolumePercent;
            case 13 -> selected == null ? 0 : pondInstrumentSelection(selected.position());
            case 14 -> performerInstrumentSelection;
            case 15 -> RibbitsUtilitiesGameplayConfig.maxMotivation();
            default -> 0;
        };
    }

    void changeSetting(int action, int selectedMonitorIndex) {
        switch (action) {
            case 2 -> volumePercent = Math.max(0, volumePercent - 10);
            case 3 -> volumePercent = Math.min(100, volumePercent + 10);
            case 4 -> performanceLoops = Math.max(1, performanceLoops - 1);
            case 5 -> performanceLoops = Math.min(10, performanceLoops + 1);
            case 6 -> scheduleEnabled = !scheduleEnabled;
            case 7 -> scheduledTime = Math.floorMod(scheduledTime - 100, 24_000);
            case 8 -> scheduledTime = Math.floorMod(scheduledTime + 100, 24_000);
            case 9 -> ambientVolumePercent = Math.max(0, ambientVolumePercent - 10);
            case 10 -> ambientVolumePercent = Math.min(100, ambientVolumePercent + 10);
            case 11, 12 -> {
                if (!monitoredPonds.isEmpty()) {
                    MonitorStatus selected = monitoredPonds.get(
                            Math.floorMod(selectedMonitorIndex, monitoredPonds.size()));
                    int delta = action == 11 ? -1 : 1;
                    pondInstrumentSelections.put(
                            selected.position(),
                            Math.floorMod(pondInstrumentSelection(selected.position()) + delta, 5));
                }
            }
            case 13 -> performerInstrumentSelection = Math.floorMod(performerInstrumentSelection - 1, 5);
            case 14 -> performerInstrumentSelection = Math.floorMod(performerInstrumentSelection + 1, 5);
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
            performer.updatePerformanceSettings(
                    performanceLoops, volume, ambientVolume, performerInstrumentSelection);
        }
        for (MonitorStatus status : monitoredPonds) {
            if (serverLevel.getEntity(status.ribbitUuid()) instanceof FishingPondRibbitEntity pond) {
                pond.updatePerformanceStandSettings(
                        performanceLoops, volume, pondInstrumentSelection(status.position()));
            }
        }
    }

    private void syncPerformerSettings(ServerLevel serverLevel) {
        if (ribbitUuid != null
                && serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity performer) {
            performer.updatePerformanceSettings(
                    performanceLoops,
                    volumePercent / 100.0F,
                    ambientVolumePercent / 100.0F,
                    performerInstrumentSelection);
        }
    }

    private int pondInstrumentSelection(BlockPos pondPosition) {
        return pondInstrumentSelections.getOrDefault(pondPosition, defaultPondInstrumentSelection);
    }

    boolean isPerformanceActive() {
        if (!(level instanceof ServerLevel serverLevel) || ribbitUuid == null) {
            return false;
        }
        return serverLevel.getEntity(ribbitUuid) instanceof PerformanceStandRibbitEntity ribbit
                && ribbit.hasPendingOrPlayingMusic();
    }

    List<MonitorStatus> monitoredPonds() {
        return monitoredPonds;
    }

    void dropFuel() {
        if (level != null && !level.isClientSide && !items.get(0).isEmpty()) {
            Block.popResource(level, worldPosition, items.get(0));
            items.set(0, ItemStack.EMPTY);
        }
    }

    private static boolean isDailyCostItem(ItemStack stack) {
        return RibbitsUtilitiesGameplayConfig.isPerformanceStandDailyCostItem(stack);
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return items.get(0).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? items.get(0) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0) {
            return ItemStack.EMPTY;
        }
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != 0) {
            return ItemStack.EMPTY;
        }
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != 0 || (!stack.isEmpty() && !isDailyCostItem(stack))) {
            return;
        }
        ItemStack accepted = stack;
        if (accepted.getCount() > getMaxStackSize()) {
            accepted = accepted.copyWithCount(getMaxStackSize());
        }
        items.set(0, accepted);
        if (level != null && !level.isClientSide && !accepted.isEmpty()) {
            ensureDailyFuel();
            if (!hasFuelToday()) {
                consumeDailyCost(Math.floorDiv(level.getDayTime(), 24_000L));
            }
        }
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 64;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == 0 && isDailyCostItem(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return FUEL_SLOT;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return true;
    }

    @Override
    public void clearContent() {
        items.set(0, ItemStack.EMPTY);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (anchor != null) {
            tag.put("anchor", NbtUtils.writeBlockPos(anchor));
            tag.putInt("rotation", rotation);
        }
        if (originalBarrelState != null) {
            tag.put("original_barrel_state", NbtUtils.writeBlockState(originalBarrelState));
        }
        if (originalNoteState != null) {
            tag.put("original_note_state", NbtUtils.writeBlockState(originalNoteState));
        }
        if (originalBarrelData != null) {
            tag.put("original_barrel_data", originalBarrelData.copy());
        }
        if (originalNoteData != null) {
            tag.put("original_note_data", originalNoteData.copy());
        }
        if (ribbitUuid != null) {
            tag.putUUID("ribbit_uuid", ribbitUuid);
        }
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putLong("fuel_attempt_day", fuelAttemptDay);
        tag.putLong("fueled_day", fueledDay);
        tag.putLong("last_schedule_day", lastScheduleDay);
        tag.putInt("performance_loops", performanceLoops);
        tag.putInt("volume_percent", volumePercent);
        tag.putInt("ambient_volume_percent", ambientVolumePercent);
        tag.putInt("pond_instrument_selection", defaultPondInstrumentSelection);
        tag.putInt("performer_instrument_selection", performerInstrumentSelection);
        ListTag savedPondInstruments = new ListTag();
        for (Map.Entry<BlockPos, Integer> entry : pondInstrumentSelections.entrySet()) {
            CompoundTag savedInstrument = new CompoundTag();
            savedInstrument.putLong("position", entry.getKey().asLong());
            savedInstrument.putInt("selection", entry.getValue());
            savedPondInstruments.add(savedInstrument);
        }
        tag.put("pond_instrument_selections", savedPondInstruments);
        tag.putInt("scheduled_time", scheduledTime);
        tag.putBoolean("schedule_enabled", scheduleEnabled);
        tag.putBoolean("redstone_was_powered", redstoneWasPowered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null);
        rotation = Math.floorMod(tag.getInt("rotation"), 4);
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        if (tag.contains("original_barrel_state")) {
            originalBarrelState = NbtUtils.readBlockState(blocks, tag.getCompound("original_barrel_state"));
        }
        if (tag.contains("original_note_state")) {
            originalNoteState = NbtUtils.readBlockState(blocks, tag.getCompound("original_note_state"));
        }
        originalBarrelData = tag.contains("original_barrel_data")
                ? tag.getCompound("original_barrel_data").copy()
                : null;
        originalNoteData = tag.contains("original_note_data")
                ? tag.getCompound("original_note_data").copy()
                : null;
        ribbitUuid = tag.hasUUID("ribbit_uuid") ? tag.getUUID("ribbit_uuid") : null;
        ContainerHelper.loadAllItems(tag, items, registries);
        fuelAttemptDay = tag.contains("fuel_attempt_day")
                ? tag.getLong("fuel_attempt_day")
                : Long.MIN_VALUE;
        fueledDay = tag.contains("fueled_day") ? tag.getLong("fueled_day") : Long.MIN_VALUE;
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
        defaultPondInstrumentSelection = Math.floorMod(tag.getInt("pond_instrument_selection"), 5);
        performerInstrumentSelection = Math.floorMod(tag.getInt("performer_instrument_selection"), 5);
        pondInstrumentSelections.clear();
        ListTag savedPondInstruments = tag.getList("pond_instrument_selections", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < savedPondInstruments.size(); i++) {
            CompoundTag savedInstrument = savedPondInstruments.getCompound(i);
            pondInstrumentSelections.put(
                    BlockPos.of(savedInstrument.getLong("position")),
                    Math.floorMod(savedInstrument.getInt("selection"), 5));
        }
        scheduledTime = tag.contains("scheduled_time")
                ? Math.floorMod(tag.getInt("scheduled_time"), 24_000)
                : DEFAULT_SCHEDULED_TIME;
        scheduleEnabled = tag.getBoolean("schedule_enabled");
        redstoneWasPowered = tag.getBoolean("redstone_was_powered");
    }

    record MonitorStatus(BlockPos position, int motivation, UUID ribbitUuid) {
    }
}
