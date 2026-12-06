package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.mejiro_core.multiblock.MultiblockPattern
import mejiroblight.mejiro_core.multiblock.MultiblockStructure
import mejiroblight.ribbits_utilities.RibbitsUtilities
import com.yungnickyoung.minecraft.ribbits.data.RibbitData
import com.yungnickyoung.minecraft.ribbits.module.RibbitProfessionModule
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.tags.BlockTags
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.Property
import java.util.UUID

class PerformanceStandStructure private constructor() : MultiblockStructure(
    createPattern(),
    { state -> state.`is`(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get()) }
) {
    override fun onStructureBroken(level: Level, candidate: MultiblockPattern.Candidate): Boolean =
        restoreActiveStructure(level, candidate.anchor(), candidate.rotation(), null)

    companion object {
        private val LAYERS = arrayOf(
            arrayOf(arrayOf("L", "P", "L"), arrayOf("P", "A", "P"), arrayOf("N", "P", "L")),
            arrayOf(arrayOf("F", "", "F"), arrayOf("", "", ""), arrayOf("F", "", "F")),
            arrayOf(arrayOf("F", "", "F"), arrayOf("", "LA", ""), arrayOf("F", "", "F")),
            arrayOf(arrayOf("B", "B", "B"), arrayOf("B", "B", "B"), arrayOf("B", "B", "B"))
        )
        private val RIBBITS_BLOCKS = mapOf(
            "P" to ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks"),
            "F" to ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks_fence"),
            "LA" to ResourceLocation.fromNamespaceAndPath("ribbits", "swamp_lantern"),
            "B" to ResourceLocation.fromNamespaceAndPath("ribbits", "brown_toadstool")
        )
        private val INSTANCE = PerformanceStandStructure()

        @JvmStatic
        fun matches(context: UseOnContext): Boolean {
            val rotation = INSTANCE.findMatchingRotation(context.level, context.clickedPos)
            if (rotation < 0) return false
            val notePos = INSTANCE.getPosition(context.clickedPos, rotation, 0, 2, 0)
            return !context.level.getBlockState(notePos).`is`(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())
        }

        @JvmStatic
        fun tryBuild(context: UseOnContext, activationItems: List<ItemStack>): InteractionResult {
            val level = context.level
            val anchor = context.clickedPos
            val rotation = INSTANCE.findMatchingRotation(level, anchor)
            if (rotation < 0) return InteractionResult.PASS

            if (!level.isClientSide) {
                val notePos = INSTANCE.getPosition(anchor, rotation, 0, 2, 0)
                if (level.getBlockState(notePos).`is`(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())) {
                    return InteractionResult.PASS
                }
                val originalNoteState = level.getBlockState(notePos)
                val originalNote = level.getBlockEntity(notePos)
                val originalNoteData = originalNote?.saveWithFullMetadata(level.registryAccess())
                val noteState = copyMatchingProperties(
                    originalNoteState,
                    RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get().defaultBlockState()
                )
                if (!level.setBlock(notePos, noteState, Block.UPDATE_ALL)) {
                    MultiblockStructure.restoreBlock(level, notePos, originalNoteState, originalNoteData)
                    return InteractionResult.FAIL
                }
                val stand = level.getBlockEntity(notePos) as? PerformanceStandBlockEntity
                if (stand == null) {
                    MultiblockStructure.restoreBlock(level, notePos, originalNoteState, originalNoteData)
                    RibbitsUtilities.LOGGER.error("Performance stand block entity was not created at {}", notePos)
                    return InteractionResult.FAIL
                }
                val ribbitUuid = spawnStandRibbit(level, anchor, notePos)
                if (ribbitUuid == null) {
                    MultiblockStructure.restoreBlock(level, notePos, originalNoteState, originalNoteData)
                    RibbitsUtilities.LOGGER.error("Failed to spawn the performance stand ribbit at {}", anchor)
                    return InteractionResult.FAIL
                }
                stand.configure(anchor, rotation, originalNoteState, originalNoteData, ribbitUuid)
                stand.setActivationItems(activationItems)
                INSTANCE.trackStructure(level, anchor, rotation)
            }
            return InteractionResult.sidedSuccess(level.isClientSide)
        }

        @JvmStatic
        fun registerMultiblockHandlers() {
            INSTANCE.registerHandlers()
        }

        @JvmStatic
        fun track(level: Level, anchor: BlockPos, rotation: Int) {
            INSTANCE.trackStructure(level, anchor, rotation)
        }

        @JvmStatic
        fun onRedstoneTriggered(level: Level, notePos: BlockPos) {
            if (level !is ServerLevel) return
            for (rotation in 0..3) {
                val anchor = INSTANCE.getAnchor(notePos, rotation, 0, 2, 0)
                if (INSTANCE.getPosition(anchor, rotation, 0, 2, 0) != notePos) continue
                val stand = level.getBlockEntity(notePos) as? PerformanceStandBlockEntity ?: continue
                if (stand.matchesStructure(anchor, rotation)) {
                    stand.requestPerformance()
                    return
                }
            }
        }

        @JvmStatic
        fun openSettings(ribbit: PerformanceStandRibbitEntity, player: ServerPlayer): Boolean {
            val controlPos = ribbit.stationControlPos() ?: return false
            val stand = player.level().getBlockEntity(controlPos) as? PerformanceStandBlockEntity ?: return false
            if (ribbit.uuid != stand.ribbitUuid()) return false
            return openSettings(controlPos, player)
        }

        @JvmStatic
        fun openSettings(controlPos: BlockPos, player: ServerPlayer): Boolean {
            val stand = player.level().getBlockEntity(controlPos) as? PerformanceStandBlockEntity ?: return false
            player.openMenu(
                SimpleMenuProvider(
                    { containerId, inventory, _ -> PerformanceStandSettingsMenu(containerId, inventory, stand) },
                    Component.translatable("gui.ribbits_utilities.performance_stand_settings")
                )
            ) { buffer -> buffer.writeBlockPos(controlPos) }
            return true
        }

        @JvmStatic
        fun getNotePosition(anchor: BlockPos, rotation: Int): BlockPos =
            INSTANCE.getPosition(anchor, rotation, 0, 2, 0)

        @JvmStatic
        fun onStandRibbitRemoved(ribbit: PerformanceStandRibbitEntity) {
            if (ribbit.level().isClientSide) return
            val controlPos = ribbit.stationControlPos() ?: return
            val stand = ribbit.level().getBlockEntity(controlPos) as? PerformanceStandBlockEntity ?: return
            val anchor = stand.anchor() ?: return
            restoreActiveStructure(ribbit.level(), anchor, stand.rotation(), ribbit)
        }

        private fun restoreActiveStructure(
            level: Level,
            anchor: BlockPos,
            rotation: Int,
            removingRibbit: PerformanceStandRibbitEntity?
        ): Boolean {
            val notePos = INSTANCE.getPosition(anchor, rotation, 0, 2, 0)
            if (!level.getBlockState(notePos).`is`(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get())) return false
            val stand = level.getBlockEntity(notePos) as? PerformanceStandBlockEntity ?: return false
            if (!stand.matchesStructure(anchor, rotation)) return false
            val uuid = stand.ribbitUuid() ?: return false
            if (removingRibbit != null && removingRibbit.uuid != uuid) return false
            val activationItems = stand.activationItems()
            if (removingRibbit == null) removeStandRibbit(level, anchor, uuid, activationItems)
            else {
                dropStandRibbit(level, removingRibbit.x, removingRibbit.y, removingRibbit.z)
                dropActivationItems(
                    level,
                    removingRibbit.x,
                    removingRibbit.y,
                    removingRibbit.z,
                    activationItems
                )
            }
            val state = stand.originalNoteState() ?: return false
            MultiblockStructure.restoreBlock(level, notePos, state, stand.originalNoteData())
            return true
        }

        private fun spawnStandRibbit(level: Level, anchor: BlockPos, controlPos: BlockPos): UUID? {
            val entity = RibbitsUtilities.PERFORMANCE_STAND_RIBBIT.get().create(level)
            val ribbit = entity as? PerformanceStandRibbitEntity
            if (ribbit == null) {
                entity?.discard()
                return null
            }
            val serverLevel = level as? ServerLevel
            if (serverLevel == null) {
                ribbit.discard()
                return null
            }
            ribbit.setPos(anchor.x + 0.5, anchor.y + 1.0, anchor.z + 0.5)
            ribbit.setStationControlPos(controlPos)
            ribbit.finalizeSpawn(
                serverLevel,
                serverLevel.getCurrentDifficultyAt(ribbit.blockPosition()),
                MobSpawnType.EVENT,
                null
            )
            val data: RibbitData = ribbit.ribbitData
            data.setProfession(RibbitProfessionModule.NITWIT)
            ribbit.ribbitData = data
            ribbit.yRot = level.random.nextFloat() * 360.0f
            if (!level.addFreshEntity(ribbit)) {
                ribbit.discard()
                return null
            }
            serverLevel.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                ribbit.x, ribbit.y + 0.3, ribbit.z,
                16, 0.35, 0.35, 0.35, 0.05
            )
            return ribbit.uuid
        }

        private fun removeStandRibbit(
            level: Level,
            anchor: BlockPos,
            uuid: UUID,
            activationItems: List<ItemStack>
        ) {
            val entity = (level as? ServerLevel)?.getEntity(uuid)
            var x = anchor.x + 0.5
            var y = anchor.y + 1.0
            var z = anchor.z + 0.5
            if (entity != null) {
                x = entity.x
                y = entity.y
                z = entity.z
                if (entity is PerformanceStandRibbitEntity) entity.discardForStandRemoval() else entity.discard()
            }
            dropStandRibbit(level, x, y, z)
            dropActivationItems(level, x, y, z, activationItems)
        }

        private fun dropStandRibbit(level: Level, x: Double, y: Double, z: Double) {
            val serverLevel = level as? ServerLevel ?: return
            serverLevel.sendParticles(ParticleTypes.SMOKE, x, y + 0.3, z, 16, 0.25, 0.25, 0.25, 0.02)
        }

        private fun dropActivationItems(level: Level, x: Double, y: Double, z: Double, items: List<ItemStack>) {
            if (level !is ServerLevel) return
            items.filterNot(ItemStack::isEmpty).forEach { stack ->
                level.addFreshEntity(ItemEntity(level, x, y, z, stack.copy()))
            }
        }

        private fun copyMatchingProperties(source: BlockState, initialTarget: BlockState): BlockState {
            var target = initialTarget
            for (property in source.properties) {
                if (target.hasProperty(property)) target = copyProperty(source, target, property)
            }
            return target
        }

        private fun <T : Comparable<T>> copyProperty(
            source: BlockState,
            target: BlockState,
            property: Property<T>
        ): BlockState = target.setValue(property, source.getValue(property))

        private fun createPattern(): MultiblockPattern {
            val matchers = HashMap<String, MultiblockPattern.CellMatcher>()
            matchers["A"] = MultiblockPattern.CellMatcher { state, _ -> state.`is`(Blocks.AMETHYST_BLOCK) }
            matchers["L"] = MultiblockPattern.CellMatcher { state, _ -> state.`is`(BlockTags.LOGS) }
            matchers["N"] = MultiblockPattern.CellMatcher { state, active ->
                state.`is`(Blocks.NOTE_BLOCK) ||
                    (active && state.`is`(RibbitsUtilities.PERFORMANCE_STAND_NOTE_BLOCK.get()))
            }
            RIBBITS_BLOCKS.forEach { (cell, block) ->
                matchers[cell] = MultiblockPattern.CellMatcher { state, _ ->
                    block == BuiltInRegistries.BLOCK.getKey(state.block)
                }
            }
            return MultiblockPattern(LAYERS, 1, 1, matchers)
        }
    }
}
