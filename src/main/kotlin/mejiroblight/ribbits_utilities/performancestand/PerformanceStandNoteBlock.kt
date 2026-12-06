package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.NoteBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.phys.BlockHitResult

class PerformanceStandNoteBlock(properties: Properties) : NoteBlock(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity =
        PerformanceStandBlockEntity(pos, state)

    override fun <T : BlockEntity> getTicker(
        level: Level,
        state: BlockState,
        type: BlockEntityType<T>
    ): BlockEntityTicker<T>? {
        if (level.isClientSide || type !== RibbitsUtilities.PERFORMANCE_STAND_BLOCK_ENTITY.get()) return null
        return BlockEntityTicker { tickLevel, tickPos, tickState, blockEntity ->
            if (blockEntity is PerformanceStandBlockEntity) {
                PerformanceStandBlockEntity.serverTick(tickLevel, tickPos, tickState, blockEntity)
            }
        }
    }

    override fun useWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hit: BlockHitResult
    ): InteractionResult {
        if (level.isClientSide) return InteractionResult.SUCCESS
        if (player is ServerPlayer && PerformanceStandStructure.openSettings(pos, player)) {
            return InteractionResult.SUCCESS
        }
        return InteractionResult.PASS
    }

    override fun getPistonPushReaction(state: BlockState): PushReaction = PushReaction.BLOCK

    override fun neighborChanged(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        neighborBlock: Block,
        fromPos: BlockPos,
        isMoving: Boolean
    ) {
        val risingEdge = !state.getValue(POWERED) && level.hasNeighborSignal(pos)
        super.neighborChanged(state, level, pos, neighborBlock, fromPos, isMoving)
        if (risingEdge && !level.isClientSide) {
            PerformanceStandStructure.onRedstoneTriggered(level, pos)
        }
    }
}
