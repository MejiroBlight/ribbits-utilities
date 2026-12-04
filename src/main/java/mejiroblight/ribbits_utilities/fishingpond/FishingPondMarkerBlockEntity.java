package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class FishingPondMarkerBlockEntity extends BlockEntity implements WorldlyContainer {
    private static final int INPUT_SLOT_COUNT = FishingPondTrade.MAX_INGREDIENTS;
    private static final int OUTPUT_SLOT = INPUT_SLOT_COUNT;
    private static final int TRADE_SLOT_COUNT = INPUT_SLOT_COUNT + 1;
    private static final int JUNK_SLOT_START = TRADE_SLOT_COUNT;
    private static final int JUNK_SLOT_COUNT = 27;
    private static final int CONTAINER_SIZE = JUNK_SLOT_START + JUNK_SLOT_COUNT;
    private static final int[] INPUT_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] OUTPUT_SLOTS = {OUTPUT_SLOT};
    private static final int[] OUTPUT_AND_JUNK_SLOTS = createOutputAndJunkSlots();

    private BlockPos anchor;
    private int rotation;
    private BlockState originalTradeBoxState;
    private CompoundTag originalTradeBoxData;
    private UUID pondRibbitUuid;
    private final NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
    private final ContainerData progressData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> durationTicks;
                case 2 -> junkHopperOutputEnabled ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> progress = value;
                case 1 -> durationTicks = Math.max(0, Math.min(value, Short.MAX_VALUE));
                case 2 -> junkHopperOutputEnabled = value != 0;
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };
    private FishingPondTrade selectedTrade;
    private int progress;
    private int durationTicks;
    private int fishingProgress;
    private boolean junkHopperOutputEnabled;

    private static int[] createOutputAndJunkSlots() {
        int[] slots = new int[JUNK_SLOT_COUNT + 1];
        slots[0] = OUTPUT_SLOT;
        for (int i = 0; i < JUNK_SLOT_COUNT; i++) {
            slots[i + 1] = JUNK_SLOT_START + i;
        }
        return slots;
    }

    public FishingPondMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(RibbitsUtilities.FISHING_POND_MARKER.get(), pos, state);
    }

    void configure(
            BlockPos anchor,
            int rotation,
            BlockState originalTradeBoxState,
            CompoundTag originalTradeBoxData) {
        this.anchor = anchor.immutable();
        this.rotation = rotation;
        this.originalTradeBoxState = originalTradeBoxState;
        this.originalTradeBoxData = originalTradeBoxData.copy();
        setChanged();
    }

    boolean matchesStructure(BlockPos anchor, int rotation) {
        return this.anchor != null
                && this.anchor.equals(anchor)
                && this.rotation == rotation
                && pondRibbitUuid != null
                && originalTradeBoxState != null
                && originalTradeBoxData != null;
    }

    BlockState originalTradeBoxState() {
        return originalTradeBoxState;
    }

    CompoundTag originalTradeBoxData() {
        return originalTradeBoxData.copy();
    }

    void setPondRibbitUuid(UUID pondRibbitUuid) {
        this.pondRibbitUuid = pondRibbitUuid;
        setChanged();
    }

    UUID pondRibbitUuid() {
        return pondRibbitUuid;
    }

    FishingPondTrade selectedTrade() {
        return selectedTrade;
    }

    int progress() {
        return progress;
    }

    ContainerData progressData() {
        return progressData;
    }

    int requiredCount(int slot) {
        if (selectedTrade == null || slot < 0 || slot >= selectedTrade.requirements().size()) {
            return 0;
        }
        return selectedTrade.requirements().get(slot).count();
    }

    boolean isProcessing() {
        return progress > 0;
    }

    boolean junkHopperOutputEnabled() {
        return junkHopperOutputEnabled;
    }

    void setJunkHopperOutputEnabled(boolean enabled) {
        if (junkHopperOutputEnabled == enabled) {
            return;
        }
        junkHopperOutputEnabled = enabled;
        setChanged();
    }

    void selectTrade(FishingPondTrade trade) {
        if (selectedTrade != null && selectedTrade.id().equals(trade.id())) {
            return;
        }

        dropInputs();
        selectedTrade = trade;
        durationTicks = trade.durationTicks();
        progress = 0;
        markInventoryChanged();
    }

    void clearTrade() {
        if (selectedTrade == null) {
            return;
        }

        dropInputs();
        selectedTrade = null;
        durationTicks = 0;
        progress = 0;
        markInventoryChanged();
    }

    void dropAllContents() {
        if (level != null && !level.isClientSide) {
            for (int slot = 0; slot < items.size(); slot++) {
                Block.popResource(level, worldPosition, items.get(slot));
                items.set(slot, ItemStack.EMPTY);
            }
        }
        progress = 0;
        fishingProgress = 0;
        markInventoryChanged();
    }

    @Override
    public int getContainerSize() {
        return CONTAINER_SIZE;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < CONTAINER_SIZE ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        if (slot < 0 || slot >= CONTAINER_SIZE || (slot < INPUT_SLOT_COUNT && isProcessing())) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = ContainerHelper.removeItem(items, slot, count);
        if (!removed.isEmpty()) {
            markInventoryChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= CONTAINER_SIZE || (slot < INPUT_SLOT_COUNT && isProcessing())) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = ContainerHelper.takeItem(items, slot);
        if (!removed.isEmpty()) {
            markInventoryChanged();
        }
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= CONTAINER_SIZE) {
            return;
        }

        if (level != null && level.isClientSide) {
            items.set(slot, stack);
            return;
        }

        if (slot >= INPUT_SLOT_COUNT) {
            return;
        }
        if (!stack.isEmpty() && !matchesTradeInput(slot, stack)) {
            return;
        }

        if (!stack.isEmpty()) {
            stack = stack.copyWithCount(Math.min(stack.getCount(), stack.getMaxStackSize()));
        }
        items.set(slot, stack);
        markInventoryChanged();
    }

    @Override
    public void setChanged() {
        super.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !isProcessing() && matchesTradeInput(slot, stack);
    }

    private boolean matchesTradeInput(int slot, ItemStack stack) {
        if (selectedTrade == null || stack.isEmpty()
                || slot < 0 || slot >= selectedTrade.requirements().size()) {
            return false;
        }
        FishingPondTrade.Requirement requirement = selectedTrade.requirements().get(slot);
        return ItemStack.isSameItemSameComponents(requirement.item(), stack);
    }

    @Override
    public void clearContent() {
        if (isProcessing()) {
            return;
        }
        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, ItemStack.EMPTY);
        }
        markInventoryChanged();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side != Direction.DOWN) {
            return INPUT_SLOTS;
        }
        return junkHopperOutputEnabled ? OUTPUT_AND_JUNK_SLOTS : OUTPUT_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != Direction.DOWN && matchesTradeInput(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN
                && (slot == OUTPUT_SLOT
                        || (junkHopperOutputEnabled && slot >= JUNK_SLOT_START && slot < CONTAINER_SIZE));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FishingPondMarkerBlockEntity blockEntity) {
        if (blockEntity.anchor != null) {
            FishingPondStructure.track(level, blockEntity.anchor, blockEntity.rotation);
        }

        boolean wasProcessing = blockEntity.isProcessing();
        if (blockEntity.selectedTrade == null || !blockEntity.canAcceptNextResult()
                || !blockEntity.hasCompleteInputs()) {
            if (blockEntity.progress != 0) {
                blockEntity.progress = 0;
                blockEntity.markInventoryChanged();
            }
            if (!wasProcessing && level instanceof ServerLevel serverLevel) {
                blockEntity.advanceFishing(serverLevel);
            }
            return;
        }

        blockEntity.progress++;
        if (blockEntity.progress >= blockEntity.selectedTrade.durationTicks()) {
            for (int slot = 0; slot < blockEntity.selectedTrade.requirements().size(); slot++) {
                ItemStack input = blockEntity.items.get(slot);
                input.shrink(blockEntity.selectedTrade.requirements().get(slot).count());
                if (input.isEmpty()) {
                    blockEntity.items.set(slot, ItemStack.EMPTY);
                }
            }
            ItemStack result = blockEntity.selectedTrade.result();
            ItemStack output = blockEntity.items.get(OUTPUT_SLOT);
            if (output.isEmpty()) {
                blockEntity.items.set(OUTPUT_SLOT, result);
            } else {
                output.grow(result.getCount());
            }
            level.playSound(
                    null, pos, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            blockEntity.progress = 0;
            blockEntity.markInventoryChanged();
        } else {
            blockEntity.setChanged();
            if (blockEntity.anchor != null && blockEntity.progress % 10 == 0
                    && level instanceof ServerLevel serverLevel) {
                blockEntity.spawnProcessingParticles(serverLevel);
            }
        }
    }

    private void advanceFishing(ServerLevel serverLevel) {
        fishingProgress++;
        if (fishingProgress >= RibbitsUtilitiesGameplayConfig.fishingIntervalTicks()) {
            fishingProgress = 0;
            rollFishingLoot(serverLevel);
        }
        setChanged();
    }

    private void rollFishingLoot(ServerLevel serverLevel) {
        if (anchor == null) {
            return;
        }

        BlockPos waterPos = FishingPondStructure.getWaterPosition(
                anchor, rotation, serverLevel.random.nextInt(3));
        Vec3 origin = Vec3.atCenterOf(waterPos);
        FishingHook fishingHook = new FishingHook(EntityType.FISHING_BOBBER, serverLevel);
        fishingHook.setPos(origin);

        LootParams.Builder lootParams = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.THIS_ENTITY, fishingHook)
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
                .withLuck(0.0F);
        if (pondRibbitUuid != null
                && serverLevel.getEntity(pondRibbitUuid) instanceof FishingPondRibbitEntity ribbit) {
            lootParams.withParameter(LootContextParams.ATTACKING_ENTITY, ribbit);
        }

        var lootTable = serverLevel.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING);
        for (ItemStack caught : lootTable.getRandomItems(lootParams.create(LootContextParamSets.FISHING))) {
            if (!caught.isEmpty() && !caught.is(ItemTags.FISHES)) {
                addJunkItem(caught);
            }
        }
        setChanged();
    }

    private void addJunkItem(ItemStack caught) {
        ItemStack remaining = caught.copy();
        for (int slot = JUNK_SLOT_START; slot < CONTAINER_SIZE && !remaining.isEmpty(); slot++) {
            ItemStack stored = items.get(slot);
            if (stored.isEmpty()
                    || !ItemStack.isSameItemSameComponents(stored, remaining)
                    || stored.getCount() >= stored.getMaxStackSize()) {
                continue;
            }
            int moved = Math.min(remaining.getCount(), stored.getMaxStackSize() - stored.getCount());
            stored.grow(moved);
            remaining.shrink(moved);
        }
        for (int slot = JUNK_SLOT_START; slot < CONTAINER_SIZE && !remaining.isEmpty(); slot++) {
            if (!items.get(slot).isEmpty()) {
                continue;
            }
            int moved = Math.min(remaining.getCount(), remaining.getMaxStackSize());
            items.set(slot, remaining.copyWithCount(moved));
            remaining.shrink(moved);
        }
        if (!remaining.isEmpty() && level != null) {
            Block.popResource(level, worldPosition, remaining);
        }
        markInventoryChanged();
    }

    private void spawnProcessingParticles(ServerLevel level) {
        BlockPos waterPos = FishingPondStructure.getWaterPosition(
                anchor, rotation, level.random.nextInt(3));
        double x = waterPos.getX() + 0.5D;
        double surfaceY = waterPos.getY() + 1.0D;
        double z = waterPos.getZ() + 0.5D;
        level.sendParticles(ParticleTypes.BUBBLE, x, surfaceY - 0.18D, z, 2, 0.08D, 0.04D, 0.08D, 0.01D);
        level.sendParticles(ParticleTypes.SPLASH, x, surfaceY, z, 4, 0.12D, 0.02D, 0.12D, 0.02D);
    }

    private boolean hasCompleteInputs() {
        if (selectedTrade == null) {
            return false;
        }
        for (int slot = 0; slot < selectedTrade.requirements().size(); slot++) {
            FishingPondTrade.Requirement requirement = selectedTrade.requirements().get(slot);
            ItemStack input = items.get(slot);
            if (!ItemStack.isSameItemSameComponents(requirement.item(), input)
                    || input.getCount() < requirement.count()) {
                return false;
            }
        }
        for (int slot = selectedTrade.requirements().size(); slot < INPUT_SLOT_COUNT; slot++) {
            if (!items.get(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean canAcceptNextResult() {
        if (selectedTrade == null) {
            return false;
        }

        ItemStack result = selectedTrade.result();
        ItemStack output = items.get(OUTPUT_SLOT);
        if (output.isEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(output, result)
                && (long) output.getCount() + result.getCount()
                        <= Math.min(output.getMaxStackSize(), result.getMaxStackSize());
    }

    private void dropInputs() {
        if (level != null && !level.isClientSide) {
            for (int slot = 0; slot < INPUT_SLOT_COUNT; slot++) {
                Block.popResource(level, worldPosition, items.get(slot));
                items.set(slot, ItemStack.EMPTY);
            }
        }
        progress = 0;
    }

    private void markInventoryChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (anchor != null && originalTradeBoxState != null && originalTradeBoxData != null) {
            tag.put("anchor", NbtUtils.writeBlockPos(anchor));
            tag.putInt("rotation", rotation);
            tag.put("original_trade_box_state", NbtUtils.writeBlockState(originalTradeBoxState));
            tag.put("original_trade_box_data", originalTradeBoxData.copy());
            if (pondRibbitUuid != null) {
                tag.putUUID("pond_ribbit_uuid", pondRibbitUuid);
            }
        }

        ListTag savedItems = new ListTag();
        for (int slot = 0; slot < items.size(); slot++) {
            if (!items.get(slot).isEmpty()) {
                CompoundTag savedStack = new CompoundTag();
                savedStack.putByte("slot", (byte) slot);
                savedStack.put("stack", items.get(slot).save(registries));
                savedItems.add(savedStack);
            }
        }
        tag.put("items", savedItems);
        if (selectedTrade != null) {
            tag.put("selected_trade", selectedTrade.save(registries));
        }
        tag.putInt("progress", progress);
        tag.putInt("fishing_progress", fishingProgress);
        tag.putBoolean("junk_hopper_output_enabled", junkHopperOutputEnabled);
        if (pondRibbitUuid != null) {
            tag.putUUID("pond_ribbit_uuid", pondRibbitUuid);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null);
        rotation = tag.getInt("rotation");

        if (tag.contains("original_trade_box_state")) {
            var blocks = registries.lookupOrThrow(Registries.BLOCK);
            originalTradeBoxState = NbtUtils.readBlockState(blocks, tag.getCompound("original_trade_box_state"));
        }
        if (tag.contains("original_trade_box_data")) {
            originalTradeBoxData = tag.getCompound("original_trade_box_data").copy();
        }
        if (tag.hasUUID("pond_ribbit_uuid")) {
            pondRibbitUuid = tag.getUUID("pond_ribbit_uuid");
        }

        for (int slot = 0; slot < items.size(); slot++) {
            items.set(slot, ItemStack.EMPTY);
        }
        ListTag savedItems = tag.getList("items", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < savedItems.size(); i++) {
            CompoundTag savedStack = savedItems.getCompound(i);
            int slot = savedStack.getByte("slot");
            if (slot >= 0 && slot < items.size()) {
                ItemStack stack = ItemStack.parse(registries, savedStack.getCompound("stack")).orElse(ItemStack.EMPTY);
                if (slot == OUTPUT_SLOT && !stack.isEmpty() && stack.getCount() > stack.getMaxStackSize()) {
                    stack.setCount(stack.getMaxStackSize());
                }
                items.set(slot, stack);
            }
        }
        selectedTrade = tag.contains("selected_trade", CompoundTag.TAG_COMPOUND)
                ? FishingPondTrade.load(tag.getCompound("selected_trade"), registries).orElse(null)
                : null;
        durationTicks = selectedTrade == null ? 0 : selectedTrade.durationTicks();
        progress = selectedTrade == null ? 0 : Math.max(0, Math.min(tag.getInt("progress"), durationTicks));
        int fishingInterval = RibbitsUtilitiesGameplayConfig.fishingIntervalTicks();
        fishingProgress = Math.max(0, Math.min(tag.getInt("fishing_progress"), fishingInterval - 1));
        junkHopperOutputEnabled = tag.getBoolean("junk_hopper_output_enabled");
    }
}
