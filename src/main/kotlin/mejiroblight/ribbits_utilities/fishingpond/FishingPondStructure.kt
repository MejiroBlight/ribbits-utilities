package mejiroblight.ribbits_utilities.fishingpond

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
import java.util.UUID

class FishingPondStructure private constructor() : MultiblockStructure(
    createPattern(),
    { state -> state.`is`(RibbitsUtilities.TRADE_BOX.get()) }
) {
    override fun onStructureBroken(level: Level, candidate: MultiblockPattern.Candidate): Boolean =
        restoreActiveStructure(level, candidate.anchor(), candidate.rotation(), null)

    override fun onStructureInvalidated(level: Level, candidate: MultiblockPattern.Candidate): Boolean {
        val anchor = candidate.anchor()
        val rotation = candidate.rotation()
        if (removePondIfWaterMissing(level, anchor, rotation)) return false
        return super.onStructureInvalidated(level, candidate)
    }

    companion object {
        private val LAYERS = arrayOf(
            arrayOf(
                arrayOf("L", "P", "P", "L"),
                arrayOf("P", "A", "W", "P"),
                arrayOf("P", "W", "W", "P"),
                arrayOf("L", "P", "P", "BA")
            ),
            arrayOf(
                arrayOf("L", "F", "F", "L"),
                arrayOf("F", "", "", ""),
                arrayOf("", "", "LP", ""),
                arrayOf("F", "", "", "F")
            ),
            arrayOf(
                arrayOf("L", "LA", "", "L"),
                arrayOf("", "", "", ""),
                arrayOf("", "", "", ""),
                arrayOf("F", "", "", "F")
            ),
            arrayOf(
                arrayOf("B", "B", "B", "B"),
                arrayOf("B", "B", "B", "B"),
                arrayOf("B", "B", "B", "B"),
                arrayOf("B", "B", "B", "B")
            ),
            arrayOf(
                arrayOf("", "", "", ""),
                arrayOf("", "R", "R", ""),
                arrayOf("", "R", "R", ""),
                arrayOf("", "", "", "")
            )
        )
        private val RIBBITS_BLOCKS = mapOf(
            "P" to ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks"),
            "F" to ResourceLocation.fromNamespaceAndPath("ribbits", "mossy_oak_planks_fence"),
            "LP" to ResourceLocation.fromNamespaceAndPath("ribbits", "giant_lilypad"),
            "LA" to ResourceLocation.fromNamespaceAndPath("ribbits", "swamp_lantern"),
            "B" to ResourceLocation.fromNamespaceAndPath("ribbits", "brown_toadstool"),
            "R" to ResourceLocation.fromNamespaceAndPath("ribbits", "red_toadstool")
        )
        private val INSTANCE = FishingPondStructure()

        @JvmStatic
        fun matches(context: UseOnContext): Boolean {
            val rotation = INSTANCE.findMatchingRotation(context.level, context.clickedPos)
            if (rotation < 0) return false
            val tradeBoxPos = INSTANCE.getPosition(context.clickedPos, rotation, 0, 3, 3)
            return !context.level.getBlockState(tradeBoxPos).`is`(RibbitsUtilities.TRADE_BOX.get())
        }

        @JvmStatic
        fun tryBuild(context: UseOnContext, activationItems: List<ItemStack>): InteractionResult {
            val level = context.level
            val anchor = context.clickedPos
            val rotation = INSTANCE.findMatchingRotation(level, anchor)
            if (rotation < 0) return InteractionResult.PASS

            if (!level.isClientSide) {
                val tradeBoxPos = INSTANCE.getPosition(anchor, rotation, 0, 3, 3)
                if (level.getBlockState(tradeBoxPos).`is`(RibbitsUtilities.TRADE_BOX.get())) {
                    return InteractionResult.PASS
                }
                val originalTradeBoxState = level.getBlockState(tradeBoxPos)
                val originalTradeBox = level.getBlockEntity(tradeBoxPos)
                if (originalTradeBox == null) {
                    RibbitsUtilities.LOGGER.error("Fishing pond barrel has no block entity")
                    return InteractionResult.FAIL
                }
                val originalTradeBoxData = originalTradeBox.saveWithFullMetadata(level.registryAccess())
                if (!level.setBlock(
                        tradeBoxPos,
                        RibbitsUtilities.TRADE_BOX.get().defaultBlockState(),
                        Block.UPDATE_ALL
                    )
                ) return InteractionResult.FAIL

                val marker = level.getBlockEntity(tradeBoxPos) as? FishingPondMarkerBlockEntity
                if (marker == null) {
                    MultiblockStructure.restoreBlock(level, tradeBoxPos, originalTradeBoxState, originalTradeBoxData)
                    RibbitsUtilities.LOGGER.error("Fishing pond trade box block entity was not created")
                    return InteractionResult.FAIL
                }
                marker.configure(anchor, rotation, originalTradeBoxState, originalTradeBoxData)
                marker.setActivationItems(activationItems)
                INSTANCE.trackStructure(level, anchor, rotation)
                val pondRibbitUuid = spawnPondFisherman(level, anchor)
                if (pondRibbitUuid == null) {
                    MultiblockStructure.restoreBlock(level, tradeBoxPos, originalTradeBoxState, originalTradeBoxData)
                    RibbitsUtilities.LOGGER.error("Failed to spawn the fishing pond fisherman ribbit")
                    return InteractionResult.FAIL
                }
                marker.setPondRibbitUuid(pondRibbitUuid)
            }
            return InteractionResult.sidedSuccess(level.isClientSide)
        }

        @JvmStatic
        fun openTradeSelection(ribbit: FishingPondRibbitEntity, player: ServerPlayer): Boolean {
            val serverLevel = ribbit.level() as? ServerLevel ?: return false
            val anchor = BlockPos.containing(ribbit.position()).below()
            for (rotation in 0..3) {
                val tradeBoxPos = INSTANCE.getPosition(anchor, rotation, 0, 3, 3)
                val tradeBox = serverLevel.getBlockEntity(tradeBoxPos) as? FishingPondMarkerBlockEntity ?: continue
                if (ribbit.uuid != tradeBox.pondRibbitUuid()) continue
                val trades = FishingPondTradeCatalog.getTrades(ribbit)
                val selectedTrade = tradeBox.selectedTrade()
                val selectedIndex = trades.indexOfFirst { it.id() == selectedTrade?.id() }
                player.openMenu(
                    SimpleMenuProvider(
                        { containerId, inventory, _ ->
                            PondTradeSelectionMenu(containerId, inventory, tradeBox, trades, selectedIndex)
                        },
                        Component.translatable("gui.ribbits_utilities.pond_trade_selection")
                    )
                ) { buffer ->
                    buffer.writeBlockPos(tradeBox.blockPos)
                    buffer.writeVarInt(trades.size)
                    trades.forEach { FishingPondTrade.STREAM_CODEC.encode(buffer, it) }
                    buffer.writeVarInt(selectedIndex)
                }
                return true
            }
            return false
        }

        @JvmStatic
        fun findMarker(ribbit: FishingPondRibbitEntity): FishingPondMarkerBlockEntity? {
            val serverLevel = ribbit.level() as? ServerLevel ?: return null
            val anchor = BlockPos.containing(ribbit.position()).below()
            for (rotation in 0..3) {
                val markerPos = INSTANCE.getPosition(anchor, rotation, 0, 3, 3)
                val marker = serverLevel.getBlockEntity(markerPos) as? FishingPondMarkerBlockEntity ?: continue
                if (ribbit.uuid == marker.pondRibbitUuid()) return marker
            }
            return null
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
        fun onPondFishermanRemoved(ribbit: FishingPondRibbitEntity) {
            val level = ribbit.level()
            if (level.isClientSide) return
            val anchor = BlockPos.containing(ribbit.position()).below()
            for (rotation in 0..3) {
                if (restoreActiveStructure(level, anchor, rotation, ribbit)) return
            }
        }

        private fun restoreActiveStructure(
            level: Level,
            anchor: BlockPos,
            rotation: Int,
            removingRibbit: FishingPondRibbitEntity?
        ): Boolean {
            val tradeBoxPos = INSTANCE.getPosition(anchor, rotation, 0, 3, 3)
            if (!level.getBlockState(tradeBoxPos).`is`(RibbitsUtilities.TRADE_BOX.get())) return false
            val marker = level.getBlockEntity(tradeBoxPos) as? FishingPondMarkerBlockEntity ?: return false
            if (!marker.matchesStructure(anchor, rotation)) return false
            val uuid = marker.pondRibbitUuid() ?: return false
            if (removingRibbit != null && uuid != removingRibbit.uuid) return false
            val originalState = marker.originalTradeBoxState() ?: return false
            val originalData = marker.originalTradeBoxData()
            val activationItems = marker.activationItems()
            if (removingRibbit == null) removePondFisherman(level, anchor, uuid, activationItems)
            else {
                dropPondFisherman(level, removingRibbit.x, removingRibbit.y, removingRibbit.z)
                dropActivationItems(
                    level,
                    removingRibbit.x,
                    removingRibbit.y,
                    removingRibbit.z,
                    activationItems
                )
            }
            marker.dropAllContents()
            MultiblockStructure.restoreBlock(level, tradeBoxPos, originalState, originalData)
            return true
        }

        private fun spawnPondFisherman(level: Level, anchor: BlockPos): UUID? {
            val entity = RibbitsUtilities.POND_FISHERMAN_RIBBIT.get().create(level)
            val ribbit = entity as? FishingPondRibbitEntity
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
            ribbit.finalizeSpawn(
                serverLevel,
                serverLevel.getCurrentDifficultyAt(ribbit.blockPosition()),
                MobSpawnType.EVENT,
                null
            )
            val data: RibbitData = ribbit.ribbitData
            data.setProfession(RibbitProfessionModule.FISHERMAN)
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

        private fun removePondFisherman(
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
                if (entity is FishingPondRibbitEntity) entity.discardForPondRemoval() else entity.discard()
            }
            dropPondFisherman(level, x, y, z)
            dropActivationItems(level, x, y, z, activationItems)
        }

        private fun dropPondFisherman(level: Level, x: Double, y: Double, z: Double) {
            val serverLevel = level as? ServerLevel ?: return
            serverLevel.sendParticles(ParticleTypes.SMOKE, x, y + 0.3, z, 16, 0.25, 0.25, 0.25, 0.02)
        }

        private fun dropActivationItems(level: Level, x: Double, y: Double, z: Double, items: List<ItemStack>) {
            if (level !is ServerLevel) return
            items.filterNot(ItemStack::isEmpty).forEach { stack ->
                level.addFreshEntity(ItemEntity(level, x, y, z, stack.copy()))
            }
        }

        private fun createPattern(): MultiblockPattern {
            val matchers = HashMap<String, MultiblockPattern.CellMatcher>()
            matchers["A"] = MultiblockPattern.CellMatcher { state, _ -> state.`is`(Blocks.AMETHYST_BLOCK) }
            matchers["L"] = MultiblockPattern.CellMatcher { state, _ -> state.`is`(BlockTags.LOGS) }
            matchers["W"] = MultiblockPattern.CellMatcher { state, _ -> state.`is`(Blocks.WATER) && state.fluidState.isSource }
            matchers["BA"] = MultiblockPattern.CellMatcher { state, active ->
                state.`is`(Blocks.BARREL) || (active && state.`is`(RibbitsUtilities.TRADE_BOX.get()))
            }
            RIBBITS_BLOCKS.forEach { (cell, block) ->
            matchers[cell] = MultiblockPattern.CellMatcher { state, _ ->
                block == BuiltInRegistries.BLOCK.getKey(state.block)
            }
            }
            return MultiblockPattern(LAYERS, 1, 1, matchers)
        }

        @JvmStatic
        fun getWaterPosition(anchor: BlockPos, rotation: Int, waterIndex: Int): BlockPos =
            when (waterIndex) {
                0 -> INSTANCE.getPosition(anchor, rotation, 0, 1, 2)
                1 -> INSTANCE.getPosition(anchor, rotation, 0, 2, 1)
                2 -> INSTANCE.getPosition(anchor, rotation, 0, 2, 2)
                else -> throw IllegalArgumentException("Invalid fishing pond water index: $waterIndex")
            }

        @JvmStatic
        fun removePondIfWaterMissing(level: Level, anchor: BlockPos, rotation: Int): Boolean {
            for (waterIndex in 0 until 3) {
                val waterPos = getWaterPosition(anchor, rotation, waterIndex)
                val waterState = level.getBlockState(waterPos)
                if (waterState.`is`(Blocks.ICE) || waterState.`is`(Blocks.FROSTED_ICE)) {
                    level.setBlock(waterPos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL)
                } else if (!waterState.`is`(Blocks.WATER) || !waterState.fluidState.isSource) {
                    return restoreActiveStructure(level, anchor, rotation, null)
                }
            }
            return false
        }
    }
}
