package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import java.util.Map;
import java.util.UUID;

import com.yungnickyoung.minecraft.ribbits.data.RibbitData;
import com.yungnickyoung.minecraft.ribbits.module.RibbitProfessionModule;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.tags.BlockTags;

public final class PerformanceStandStructure {
    private static final String[][][] LAYERS = {
            {
                    {"L", "P", "L"},
                    {"P", "A", "P"},
                    {"N", "P", "BA"}
            },
            {
                    {"F", "", "F"},
                    {"", "", ""},
                    {"F", "", "F"}
            },
            {
                    {"F", "", "F"},
                    {"", "LA", ""},
                    {"F", "", "F"}
            },
            {
                    {"B", "B", "B"},
                    {"B", "B", "B"},
                    {"B", "B", "B"}
            }
    };

    private static final int ANCHOR_ROW = 1;
    private static final int ANCHOR_COLUMN = 1;
    private static final Map<String, ResourceLocation> RIBBITS_BLOCKS = Map.of(
            "P", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks"),
            "F", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks_fence"),
            "LA", ResourceLocation.fromNamespaceAndPath("ribbits", "swamp_lantern"),
            "B", ResourceLocation.fromNamespaceAndPath("ribbits", "brown_toadstool"));

    private PerformanceStandStructure() {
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
            BlockPos barrelPos = getPosition(anchor, rotation, 0, 2, 2);
            BlockPos notePos = getPosition(anchor, rotation, 0, 2, 0);
            BlockState originalBarrelState = level.getBlockState(barrelPos);
            BlockState originalNoteState = level.getBlockState(notePos);
            BlockEntity originalBarrel = level.getBlockEntity(barrelPos);
            BlockEntity originalNote = level.getBlockEntity(notePos);
            if (originalBarrel == null) {
                RibbitsUtilities.LOGGER.error("Performance stand barrel has no block entity at {}", barrelPos);
                return InteractionResult.FAIL;
            }

            CompoundTag originalBarrelData = originalBarrel.saveWithFullMetadata(level.registryAccess());
            CompoundTag originalNoteData = originalNote == null
                    ? null
                    : originalNote.saveWithFullMetadata(level.registryAccess());
            BlockState barrelState = copyMatchingProperties(
                    originalBarrelState, RibbitsUtilities.PERFORMANCE_STAND_BARREL.get().defaultBlockState());
            BlockState noteState = copyMatchingProperties(
                    originalNoteState, RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get().defaultBlockState());
            boolean barrelReplaced = level.setBlock(
                    barrelPos, barrelState, Block.UPDATE_ALL);
            boolean noteReplaced = level.setBlock(notePos, noteState, Block.UPDATE_ALL);

            if (!barrelReplaced || !noteReplaced) {
                restoreBlock(level, barrelPos, originalBarrelState, originalBarrelData);
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                return InteractionResult.FAIL;
            }

            if (!(level.getBlockEntity(barrelPos) instanceof PerformanceStandBlockEntity stand)) {
                restoreBlock(level, barrelPos, originalBarrelState, originalBarrelData);
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                RibbitsUtilities.LOGGER.error("Performance stand block entity was not created at {}", barrelPos);
                return InteractionResult.FAIL;
            }

            UUID ribbitUuid = spawnStandRibbit(level, anchor, barrelPos);
            if (ribbitUuid == null) {
                restoreBlock(level, barrelPos, originalBarrelState, originalBarrelData);
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                RibbitsUtilities.LOGGER.error("Failed to spawn the performance stand ribbit at {}", anchor);
                return InteractionResult.FAIL;
            }
            stand.configure(anchor, rotation, originalBarrelState, originalBarrelData,
                    originalNoteState, originalNoteData, ribbitUuid);

            Player player = context.getPlayer();
            if (player != null && !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static boolean onBlockBroken(Level level, BlockPos brokenPos, BlockState brokenState) {
        if (level.isClientSide) {
            return false;
        }

        for (int rotation = 0; rotation < 4; rotation++) {
            for (int layer = 0; layer < LAYERS.length; layer++) {
                for (int row = 0; row < 3; row++) {
                    for (int column = 0; column < 3; column++) {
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

    static void onRedstoneTriggered(Level level, BlockPos notePos) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        for (int rotation = 0; rotation < 4; rotation++) {
            BlockPos anchor = getAnchor(notePos, rotation, 0, 2, 0);
            if (!getPosition(anchor, rotation, 0, 2, 0).equals(notePos)) {
                continue;
            }
            BlockPos barrelPos = getPosition(anchor, rotation, 0, 2, 2);
            if (level.getBlockEntity(barrelPos) instanceof PerformanceStandBlockEntity stand
                    && stand.matchesStructure(anchor, rotation)) {
                stand.requestPerformance();
                return;
            }
        }
    }

    static boolean isStructureIntact(Level level, BlockPos anchor, int rotation) {
        for (int layer = 0; layer < LAYERS.length; layer++) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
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

    static boolean openSettings(PerformanceStandRibbitEntity ribbit, ServerPlayer player) {
        BlockPos barrelPos = ribbit.stationBarrelPos();
        if (barrelPos == null
                || !(player.level().getBlockEntity(barrelPos) instanceof PerformanceStandBlockEntity stand)
                || !ribbit.getUUID().equals(stand.ribbitUuid())) {
            return false;
        }

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inventory, menuPlayer) ->
                                new PerformanceStandSettingsMenu(containerId, inventory, stand),
                        Component.translatable("gui.ribbits_utilities.performance_stand_settings")),
                buffer -> buffer.writeBlockPos(barrelPos));
        return true;
    }

    static BlockPos getNotePosition(BlockPos anchor, int rotation) {
        return getPosition(anchor, rotation, 0, 2, 0);
    }

    static void onStandRibbitRemoved(PerformanceStandRibbitEntity ribbit) {
        if (ribbit.level().isClientSide || ribbit.stationBarrelPos() == null) {
            return;
        }
        BlockPos barrelPos = ribbit.stationBarrelPos();
        if (ribbit.level().getBlockEntity(barrelPos) instanceof PerformanceStandBlockEntity stand
                && stand.anchor() != null) {
            restoreActiveStructure(ribbit.level(), stand.anchor(), stand.rotation(), ribbit);
        }
    }

    private static boolean restoreActiveStructure(
            Level level, BlockPos anchor, int rotation, PerformanceStandRibbitEntity removingRibbit) {
        BlockPos barrelPos = getPosition(anchor, rotation, 0, 2, 2);
        BlockPos notePos = getPosition(anchor, rotation, 0, 2, 0);
        if (!level.getBlockState(barrelPos).is(RibbitsUtilities.PERFORMANCE_STAND_BARREL.get())
                || !level.getBlockState(notePos).is(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())
                || !(level.getBlockEntity(barrelPos) instanceof PerformanceStandBlockEntity stand)
                || !stand.matchesStructure(anchor, rotation)
                || (removingRibbit != null && !removingRibbit.getUUID().equals(stand.ribbitUuid()))) {
            return false;
        }

        if (removingRibbit == null) {
            removeStandRibbit(level, anchor, stand.ribbitUuid());
        } else {
            dropStandEgg(level, removingRibbit.getX(), removingRibbit.getY(), removingRibbit.getZ());
        }
        stand.dropFuel();
        restoreBlock(level, barrelPos, stand.originalBarrelState(), stand.originalBarrelData());
        restoreBlock(level, notePos, stand.originalNoteState(), stand.originalNoteData());
        return true;
    }

    private static UUID spawnStandRibbit(Level level, BlockPos anchor, BlockPos barrelPos) {
        Entity entity = RibbitsUtilities.PERFORMANCE_STAND_RIBBIT.get().create(level);
        if (!(entity instanceof PerformanceStandRibbitEntity ribbit)) {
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
        ribbit.setStationBarrelPos(barrelPos);
        ribbit.finalizeSpawn(
                serverLevel,
                serverLevel.getCurrentDifficultyAt(ribbit.blockPosition()),
                MobSpawnType.EVENT,
                null);
        RibbitData data = ribbit.getRibbitData();
        data.setProfession(RibbitProfessionModule.NITWIT);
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

    private static void removeStandRibbit(Level level, BlockPos anchor, UUID uuid) {
        Entity entity = level instanceof ServerLevel serverLevel ? serverLevel.getEntity(uuid) : null;
        double x = anchor.getX() + 0.5D;
        double y = anchor.getY() + 1.0D;
        double z = anchor.getZ() + 0.5D;
        if (entity != null) {
            x = entity.getX();
            y = entity.getY();
            z = entity.getZ();
            if (entity instanceof PerformanceStandRibbitEntity ribbit) {
                ribbit.discardForStandRemoval();
            } else {
                entity.discard();
            }
        }
        dropStandEgg(level, x, y, z);
    }

    private static void dropStandEgg(Level level, double x, double y, double z) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, x, y + 0.3D, z, 16, 0.25D, 0.25D, 0.25D, 0.02D);
            level.addFreshEntity(new ItemEntity(
                    level, x, y, z, new ItemStack(RibbitsUtilities.RIBBIT_EGG.get())));
        }
    }

    private static boolean matchesStructure(Level level, BlockPos anchor, int rotation) {
        for (int layer = 0; layer < LAYERS.length; layer++) {
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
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

    private static int findMatchingRotation(Level level, BlockPos anchor) {
        for (int rotation = 0; rotation < 4; rotation++) {
            if (matchesStructure(level, anchor, rotation)) {
                return rotation;
            }
        }
        return -1;
    }

    private static boolean matchesActiveCell(String cell, BlockState state) {
        return switch (cell) {
            case "BA" -> state.is(Blocks.BARREL) || state.is(RibbitsUtilities.PERFORMANCE_STAND_BARREL.get());
            case "N" -> state.is(Blocks.NOTE_BLOCK) || state.is(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get());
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
            case "BA" -> state.is(Blocks.BARREL);
            case "N" -> state.is(Blocks.NOTE_BLOCK);
            default -> {
                ResourceLocation expected = RIBBITS_BLOCKS.get(cell);
                yield expected != null
                        && expected.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            }
        };
    }

    private static BlockState copyMatchingProperties(BlockState source, BlockState target) {
        for (Property<?> property : source.getProperties()) {
            if (target.hasProperty(property)) {
                target = copyProperty(source, target, property);
            }
        }
        return target;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(
            BlockState source, BlockState target, Property<T> property) {
        return target.setValue(property, source.getValue(property));
    }

    private static void restoreBlock(Level level, BlockPos pos, BlockState state, CompoundTag data) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (data == null) {
            return;
        }
        BlockEntity restoredEntity = BlockEntity.loadStatic(pos, state, data, level.registryAccess());
        if (restoredEntity == null) {
            RibbitsUtilities.LOGGER.error("Failed to restore block entity at {}", pos);
            return;
        }
        level.setBlockEntity(restoredEntity);
    }

    private static BlockPos getAnchor(BlockPos pos, int rotation, int layer, int row, int column) {
        return pos.subtract(getPosition(BlockPos.ZERO, rotation, layer, row, column));
    }

    private static BlockPos getPosition(BlockPos anchor, int rotation, int layer, int row, int column) {
        int x = column - ANCHOR_COLUMN;
        int z = row - ANCHOR_ROW;
        return switch (rotation) {
            case 1 -> anchor.offset(-z, layer, x);
            case 2 -> anchor.offset(-x, layer, -z);
            case 3 -> anchor.offset(z, layer, -x);
            default -> anchor.offset(x, layer, z);
        };
    }
}
