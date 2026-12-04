package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import java.util.Map;
import java.util.List;
import java.util.UUID;

import com.yungnickyoung.minecraft.ribbits.data.RibbitData;
import com.yungnickyoung.minecraft.ribbits.module.RibbitProfessionModule;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;

public final class FishingPondStructure {
    private static final String[][][] LAYERS = {
            {
                    {"L", "P", "P", "L"},
                    {"P", "A", "W", "P"},
                    {"P", "W", "W", "P"},
                    {"L", "P", "P", "BA"}
            },
            {
                    {"L", "F", "F", "L"},
                    {"F", "", "", ""},
                    {"", "", "LP", ""},
                    {"F", "", "", "F"}
            },
            {
                    {"L", "LA", "", "L"},
                    {"", "", "", ""},
                    {"", "", "", ""},
                    {"F", "", "", "F"}
            },
            {
                    {"B", "B", "B", "B"},
                    {"B", "B", "B", "B"},
                    {"B", "B", "B", "B"},
                    {"B", "B", "B", "B"}
            },
            {
                    {"", "", "", ""},
                    {"", "R", "R", ""},
                    {"", "R", "R", ""},
                    {"", "", "", ""}
            }
    };

    private static final int ANCHOR_ROW = 1;
    private static final int ANCHOR_COLUMN = 1;
    private static final Map<String, ResourceLocation> RIBBITS_BLOCKS = Map.of(
            "P", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks"),
            "F", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks_fence"),
            "LP", ResourceLocation.fromNamespaceAndPath("ribbits", "giant_lilypad"),
            "LA", ResourceLocation.fromNamespaceAndPath("ribbits", "swamp_lantern"),
            "B", ResourceLocation.fromNamespaceAndPath("ribbits", "brown_toadstool"),
            "R", ResourceLocation.fromNamespaceAndPath("ribbits", "red_toadstool"));

    private FishingPondStructure() {
    }

    public static InteractionResult tryBuild(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        if (!level.getBlockState(anchor).is(Blocks.AMETHYST_BLOCK)) {
            return InteractionResult.PASS;
        }

        int rotation = findMatchingRotation(level, anchor);
        if (rotation < 0) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            BlockPos tradeBoxPos = getPosition(anchor, rotation, 0, 3, 3);
            BlockState originalTradeBoxState = level.getBlockState(tradeBoxPos);
            BlockEntity originalTradeBox = level.getBlockEntity(tradeBoxPos);
            if (originalTradeBox == null) {
                RibbitsUtilities.LOGGER.error("Fishing pond barrel has no block entity");
                return InteractionResult.FAIL;
            }

            CompoundTag originalTradeBoxData = originalTradeBox.saveWithFullMetadata(level.registryAccess());
            boolean tradeBoxReplaced = level.setBlock(
                    tradeBoxPos, RibbitsUtilities.TRADE_BOX.get().defaultBlockState(), Block.UPDATE_ALL);

            if (!tradeBoxReplaced) {
                return InteractionResult.FAIL;
            }

            BlockEntity tradeBoxMarker = level.getBlockEntity(tradeBoxPos);
            if (!(tradeBoxMarker instanceof FishingPondMarkerBlockEntity tradeBoxData)) {
                restoreBlock(level, tradeBoxPos, originalTradeBoxState, originalTradeBoxData);
                RibbitsUtilities.LOGGER.error("Fishing pond trade box block entity was not created");
                return InteractionResult.FAIL;
            }

            tradeBoxData.configure(anchor, rotation, originalTradeBoxState, originalTradeBoxData);

            UUID pondRibbitUuid = spawnPondFisherman(level, anchor);
            if (pondRibbitUuid == null) {
                restoreBlock(level, tradeBoxPos, originalTradeBoxState, originalTradeBoxData);
                RibbitsUtilities.LOGGER.error("Failed to spawn the fishing pond fisherman ribbit");
                return InteractionResult.FAIL;
            }
            tradeBoxData.setPondRibbitUuid(pondRibbitUuid);

            Player player = context.getPlayer();
            if (player != null && !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static int findMatchingRotation(Level level, BlockPos anchor) {
        for (int rotation = 0; rotation < 4; rotation++) {
            if (matchesStructure(level, anchor, rotation)) {
                return rotation;
            }
        }
        return -1;
    }

    static boolean openTradeSelection(FishingPondRibbitEntity ribbit, ServerPlayer player) {
        if (!(ribbit.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        BlockPos anchor = BlockPos.containing(ribbit.position()).below();
        for (int rotation = 0; rotation < 4; rotation++) {
            BlockPos tradeBoxPos = getPosition(anchor, rotation, 0, 3, 3);
            if (!(serverLevel.getBlockEntity(tradeBoxPos) instanceof FishingPondMarkerBlockEntity tradeBox)
                    || !ribbit.getUUID().equals(tradeBox.pondRibbitUuid())) {
                continue;
            }

            List<FishingPondTrade> trades = FishingPondTradeCatalog.getTrades(ribbit);
            int selectedIndex = -1;
            FishingPondTrade selectedTrade = tradeBox.selectedTrade();
            if (selectedTrade != null) {
                for (int i = 0; i < trades.size(); i++) {
                    if (trades.get(i).id().equals(selectedTrade.id())) {
                        selectedIndex = i;
                        break;
                    }
                }
            }
            int initialSelectedIndex = selectedIndex;
            player.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, menuPlayer) ->
                                    new PondTradeSelectionMenu(
                                            containerId, inventory, tradeBox, trades, initialSelectedIndex),
                            Component.translatable("gui.ribbits_utilities.pond_trade_selection")),
                    buffer -> {
                        buffer.writeBlockPos(tradeBox.getBlockPos());
                        buffer.writeVarInt(trades.size());
                        trades.forEach(trade -> FishingPondTrade.STREAM_CODEC.encode(buffer, trade));
                        buffer.writeVarInt(initialSelectedIndex);
                    });
            return true;
        }

        return false;
    }

    public static FishingPondMarkerBlockEntity findMarker(FishingPondRibbitEntity ribbit) {
        if (!(ribbit.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        BlockPos anchor = BlockPos.containing(ribbit.position()).below();
        for (int rotation = 0; rotation < 4; rotation++) {
            BlockPos markerPos = getPosition(anchor, rotation, 0, 3, 3);
            if (serverLevel.getBlockEntity(markerPos) instanceof FishingPondMarkerBlockEntity marker
                    && ribbit.getUUID().equals(marker.pondRibbitUuid())) {
                return marker;
            }
        }
        return null;
    }

    private static boolean matchesStructure(Level level, BlockPos anchor, int rotation) {
        for (int layer = 0; layer < LAYERS.length; layer++) {
            for (int row = 0; row < LAYERS[layer].length; row++) {
                for (int column = 0; column < LAYERS[layer][row].length; column++) {
                    BlockPos pos = getPosition(anchor, rotation, layer, row, column);
                    if (level.isOutsideBuildHeight(pos)
                            || !matchesCell(LAYERS[layer][row][column], level.getBlockState(pos))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    static boolean isStructureIntact(Level level, BlockPos anchor, int rotation) {
        for (int layer = 0; layer < LAYERS.length; layer++) {
            for (int row = 0; row < LAYERS[layer].length; row++) {
                for (int column = 0; column < LAYERS[layer][row].length; column++) {
                    BlockPos pos = getPosition(anchor, rotation, layer, row, column);
                    if (level.isOutsideBuildHeight(pos)
                            || !matchesActiveCell(LAYERS[layer][row][column], level.getBlockState(pos))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    static void invalidate(Level level, BlockPos anchor, int rotation) {
        restoreActiveStructure(level, anchor, rotation, null);
    }

    public static boolean onBlockBroken(Level level, BlockPos brokenPos, BlockState brokenState) {
        if (level.isClientSide) {
            return false;
        }

        for (int rotation = 0; rotation < 4; rotation++) {
            for (int layer = 0; layer < LAYERS.length; layer++) {
                for (int row = 0; row < LAYERS[layer].length; row++) {
                    for (int column = 0; column < LAYERS[layer][row].length; column++) {
                        String cell = LAYERS[layer][row][column];
                        if (cell.isEmpty() || !matchesActiveCell(cell, brokenState)) {
                            continue;
                        }

                        BlockPos anchor = getAnchor(brokenPos, rotation, layer, row, column);
                        if (restoreActiveStructure(level, anchor, rotation, null)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    static void onPondFishermanRemoved(FishingPondRibbitEntity ribbit) {
        Level level = ribbit.level();
        if (level.isClientSide) {
            return;
        }

        BlockPos anchor = BlockPos.containing(ribbit.position()).below();
        for (int rotation = 0; rotation < 4; rotation++) {
            if (restoreActiveStructure(level, anchor, rotation, ribbit)) {
                return;
            }
        }
    }

    private static boolean restoreActiveStructure(
            Level level, BlockPos anchor, int rotation, FishingPondRibbitEntity removingRibbit) {
        BlockPos tradeBoxPos = getPosition(anchor, rotation, 0, 3, 3);
        if (!level.getBlockState(tradeBoxPos).is(RibbitsUtilities.TRADE_BOX.get())) {
            return false;
        }

        BlockEntity tradeBoxEntity = level.getBlockEntity(tradeBoxPos);
        if (!(tradeBoxEntity instanceof FishingPondMarkerBlockEntity tradeBoxData)
                || !tradeBoxData.matchesStructure(anchor, rotation)
                || (removingRibbit != null && !tradeBoxData.pondRibbitUuid().equals(removingRibbit.getUUID()))) {
            return false;
        }

        if (removingRibbit == null) {
            removePondFisherman(level, anchor, tradeBoxData.pondRibbitUuid());
        } else {
            dropPondFisherman(level, removingRibbit.getX(), removingRibbit.getY(), removingRibbit.getZ());
        }
        tradeBoxData.dropAllContents();
        restoreBlock(level, tradeBoxPos, tradeBoxData.originalTradeBoxState(), tradeBoxData.originalTradeBoxData());
        return true;
    }

    private static UUID spawnPondFisherman(Level level, BlockPos anchor) {
        Entity entity = RibbitsUtilities.POND_FISHERMAN_RIBBIT.get().create(level);
        if (!(entity instanceof FishingPondRibbitEntity ribbit)) {
            if (entity != null) {
                entity.discard();
            }
            return null;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            ribbit.discard();
            return null;
        }

        ribbit.setPos(anchor.getX() + 0.5D, anchor.getY() + 1.0D, anchor.getZ() + 0.5D);
        ribbit.finalizeSpawn(
                serverLevel,
                serverLevel.getCurrentDifficultyAt(ribbit.blockPosition()),
                MobSpawnType.EVENT,
                null);

        RibbitData data = ribbit.getRibbitData();
        data.setProfession(RibbitProfessionModule.FISHERMAN);
        ribbit.setRibbitData(data);
        ribbit.setYRot(level.random.nextFloat() * 360.0F);
        if (!level.addFreshEntity(ribbit)) {
            ribbit.discard();
            return null;
        }

        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                ribbit.getX(), ribbit.getY() + 0.3D, ribbit.getZ(), 16, 0.35D, 0.35D, 0.35D, 0.05D);
        return ribbit.getUUID();
    }

    private static void removePondFisherman(Level level, BlockPos anchor, UUID uuid) {
        Entity entity = level instanceof ServerLevel serverLevel ? serverLevel.getEntity(uuid) : null;
        double x = anchor.getX() + 0.5D;
        double y = anchor.getY() + 1.0D;
        double z = anchor.getZ() + 0.5D;
        if (entity != null) {
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
            if (entity instanceof FishingPondRibbitEntity ribbit) {
                ribbit.discardForPondRemoval();
            } else {
                entity.discard();
            }
        }

        dropPondFisherman(level, x, y, z);
    }

    private static void dropPondFisherman(Level level, double x, double y, double z) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, x, y + 0.3D, z, 16, 0.25D, 0.25D, 0.25D, 0.02D);
            ItemEntity egg = new ItemEntity(level, x, y, z, new ItemStack(RibbitsUtilities.RIBBIT_EGG.get()));
            level.addFreshEntity(egg);
        }
    }

    private static void restoreBlock(Level level, BlockPos pos, BlockState state, CompoundTag data) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        BlockEntity restoredEntity = BlockEntity.loadStatic(pos, state, data, level.registryAccess());
        if (restoredEntity == null) {
            RibbitsUtilities.LOGGER.error("Failed to restore block entity at {}", pos);
            return;
        }
        level.setBlockEntity(restoredEntity);
    }

    private static boolean matchesActiveCell(String cell, BlockState state) {
        return switch (cell) {
            case "BA" -> state.is(Blocks.BARREL) || state.is(RibbitsUtilities.TRADE_BOX.get());
            default -> matchesCell(cell, state);
        };
    }

    private static boolean matchesCell(String cell, BlockState state) {
        if (cell.isEmpty()) {
            return state.isAir();
        }

        return switch (cell) {
            case "A" -> state.is(Blocks.AMETHYST_BLOCK);
            case "L" -> state.is(BlockTags.LOGS);
            case "W" -> state.is(Blocks.WATER) && state.getFluidState().isSource();
            case "BA" -> state.is(Blocks.BARREL);
            default -> {
                ResourceLocation expectedBlock = RIBBITS_BLOCKS.get(cell);
                yield expectedBlock != null
                        && expectedBlock.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            }
        };
    }

    private static BlockPos getAnchor(BlockPos pos, int rotation, int layer, int row, int column) {
        BlockPos offset = getPosition(BlockPos.ZERO, rotation, layer, row, column);
        return pos.subtract(offset);
    }

    private static BlockPos getPosition(BlockPos anchor, int rotation, int layer, int row, int column) {
        int x = column - ANCHOR_COLUMN;
        int z = row - ANCHOR_ROW;
        int rotatedX;
        int rotatedZ;

        switch (rotation) {
            case 1 -> {
                rotatedX = -z;
                rotatedZ = x;
            }
            case 2 -> {
                rotatedX = -x;
                rotatedZ = -z;
            }
            case 3 -> {
                rotatedX = z;
                rotatedZ = -x;
            }
            default -> {
                rotatedX = x;
                rotatedZ = z;
            }
        }

        return anchor.offset(rotatedX, layer, rotatedZ);
    }

    static BlockPos getWaterPosition(BlockPos anchor, int rotation, int waterIndex) {
        return switch (waterIndex) {
            case 0 -> getPosition(anchor, rotation, 0, 1, 2);
            case 1 -> getPosition(anchor, rotation, 0, 2, 1);
            case 2 -> getPosition(anchor, rotation, 0, 2, 2);
            default -> throw new IllegalArgumentException("Invalid fishing pond water index: " + waterIndex);
        };
    }

    static boolean removePondIfWaterMissing(Level level, BlockPos anchor, int rotation) {
        for (int waterIndex = 0; waterIndex < 3; waterIndex++) {
            BlockPos waterPos = getWaterPosition(anchor, rotation, waterIndex);
            BlockState waterState = level.getBlockState(waterPos);
            if (waterState.is(Blocks.ICE) || waterState.is(Blocks.FROSTED_ICE)) {
                level.setBlock(waterPos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            } else if (!waterState.is(Blocks.WATER) || !waterState.getFluidState().isSource()) {
                return restoreActiveStructure(level, anchor, rotation, null);
            }
        }
        return false;
    }
}
