package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.mejiro_core.multiblock.MultiblockPattern;
import mejiroblight.mejiro_core.multiblock.MultiblockStructure;

import java.util.HashMap;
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

public final class PerformanceStandStructure extends MultiblockStructure {
    private static final String[][][] LAYERS = {
            {
                    {"L", "P", "L"},
                    {"P", "A", "P"},
                    {"N", "P", "L"}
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

    private static final Map<String, ResourceLocation> RIBBITS_BLOCKS = Map.of(
            "P", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks"),
            "F", ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks_fence"),
            "LA", ResourceLocation.fromNamespaceAndPath("ribbits", "swamp_lantern"),
            "B", ResourceLocation.fromNamespaceAndPath("ribbits", "brown_toadstool"));
    private static final PerformanceStandStructure INSTANCE = new PerformanceStandStructure();

    private PerformanceStandStructure() {
        super(
                createPattern(),
                state -> state.is(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get()));
    }

    @Override
    protected boolean onStructureBroken(Level level, MultiblockPattern.Candidate candidate) {
        return restoreActiveStructure(level, candidate.anchor(), candidate.rotation(), null);
    }

    public static InteractionResult tryBuild(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        int rotation = INSTANCE.findMatchingRotation(level, anchor);
        if (rotation < 0) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide) {
            BlockPos notePos = INSTANCE.getPosition(anchor, rotation, 0, 2, 0);
            BlockState originalNoteState = level.getBlockState(notePos);
            BlockEntity originalNote = level.getBlockEntity(notePos);
            CompoundTag originalNoteData = originalNote == null
                    ? null
                    : originalNote.saveWithFullMetadata(level.registryAccess());
            BlockState noteState = copyMatchingProperties(
                    originalNoteState, RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get().defaultBlockState());
            if (!level.setBlock(notePos, noteState, Block.UPDATE_ALL)) {
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                return InteractionResult.FAIL;
            }

            if (!(level.getBlockEntity(notePos) instanceof PerformanceStandBlockEntity stand)) {
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                RibbitsUtilities.LOGGER.error("Performance stand block entity was not created at {}", notePos);
                return InteractionResult.FAIL;
            }

            UUID ribbitUuid = spawnStandRibbit(level, anchor, notePos);
            if (ribbitUuid == null) {
                restoreBlock(level, notePos, originalNoteState, originalNoteData);
                RibbitsUtilities.LOGGER.error("Failed to spawn the performance stand ribbit at {}", anchor);
                return InteractionResult.FAIL;
            }
            stand.configure(anchor, rotation, originalNoteState, originalNoteData, ribbitUuid);
            INSTANCE.track(level, anchor, rotation);

            Player player = context.getPlayer();
            if (player != null && !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void registerMultiblockHandlers() {
        INSTANCE.registerHandlers();
    }

    static void track(Level level, BlockPos anchor, int rotation) {
        INSTANCE.trackStructure(level, anchor, rotation);
    }

    static void onRedstoneTriggered(Level level, BlockPos notePos) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        for (int rotation = 0; rotation < 4; rotation++) {
            BlockPos anchor = INSTANCE.getAnchor(notePos, rotation, 0, 2, 0);
            if (!INSTANCE.getPosition(anchor, rotation, 0, 2, 0).equals(notePos)) {
                continue;
            }
            if (level.getBlockEntity(notePos) instanceof PerformanceStandBlockEntity stand
                    && stand.matchesStructure(anchor, rotation)) {
                stand.requestPerformance();
                return;
            }
        }
    }

    static boolean openSettings(PerformanceStandRibbitEntity ribbit, ServerPlayer player) {
        BlockPos controlPos = ribbit.stationControlPos();
        if (controlPos == null
                || !(player.level().getBlockEntity(controlPos) instanceof PerformanceStandBlockEntity stand)
                || !ribbit.getUUID().equals(stand.ribbitUuid())) {
            return false;
        }

        return openSettings(controlPos, player);
    }

    static boolean openSettings(BlockPos controlPos, ServerPlayer player) {
        if (!(player.level().getBlockEntity(controlPos) instanceof PerformanceStandBlockEntity stand)) {
            return false;
        }
        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inventory, menuPlayer) ->
                                new PerformanceStandSettingsMenu(containerId, inventory, stand),
                        Component.translatable("gui.ribbits_utilities.performance_stand_settings")),
                buffer -> buffer.writeBlockPos(controlPos));
        return true;
    }

    static BlockPos getNotePosition(BlockPos anchor, int rotation) {
        return INSTANCE.getPosition(anchor, rotation, 0, 2, 0);
    }

    static void onStandRibbitRemoved(PerformanceStandRibbitEntity ribbit) {
        if (ribbit.level().isClientSide || ribbit.stationControlPos() == null) {
            return;
        }
        BlockPos controlPos = ribbit.stationControlPos();
        if (ribbit.level().getBlockEntity(controlPos) instanceof PerformanceStandBlockEntity stand
                && stand.anchor() != null) {
            restoreActiveStructure(ribbit.level(), stand.anchor(), stand.rotation(), ribbit);
        }
    }

    private static boolean restoreActiveStructure(
            Level level, BlockPos anchor, int rotation, PerformanceStandRibbitEntity removingRibbit) {
        BlockPos notePos = INSTANCE.getPosition(anchor, rotation, 0, 2, 0);
        if (!level.getBlockState(notePos).is(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())
                || !(level.getBlockEntity(notePos) instanceof PerformanceStandBlockEntity stand)
                || !stand.matchesStructure(anchor, rotation)
                || (removingRibbit != null && !removingRibbit.getUUID().equals(stand.ribbitUuid()))) {
            return false;
        }

        if (removingRibbit == null) {
            removeStandRibbit(level, anchor, stand.ribbitUuid());
        } else {
            dropStandEgg(level, removingRibbit.getX(), removingRibbit.getY(), removingRibbit.getZ());
        }
        restoreBlock(level, notePos, stand.originalNoteState(), stand.originalNoteData());
        return true;
    }

    private static UUID spawnStandRibbit(Level level, BlockPos anchor, BlockPos controlPos) {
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
        ribbit.setStationControlPos(controlPos);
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

    private static MultiblockPattern createPattern() {
        Map<String, MultiblockPattern.CellMatcher> matchers = new HashMap<>();
        matchers.put("A", (state, active) -> state.is(Blocks.AMETHYST_BLOCK));
        matchers.put("L", (state, active) -> state.is(BlockTags.LOGS));
        matchers.put("N", (state, active) ->
                state.is(Blocks.NOTE_BLOCK) || (active && state.is(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())));
        RIBBITS_BLOCKS.forEach((cell, block) -> matchers.put(
                cell, (state, active) -> block.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()))));
        return new MultiblockPattern(LAYERS, 1, 1, matchers);
    }
}
