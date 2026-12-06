package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityTicker
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult

class FishingPondMarkerBlock(properties: Properties) : Block(properties), EntityBlock {
    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity =
        FishingPondMarkerBlockEntity(pos, state)

    override fun useWithoutItem(
        state: BlockState,
        level: Level,
        pos: BlockPos,
        player: Player,
        hit: BlockHitResult
    ): InteractionResult {
        if (!state.`is`(RibbitsUtilities.TRADE_BOX.get())) return InteractionResult.PASS

        if (!level.isClientSide && player is ServerPlayer) {
            val blockEntity = level.getBlockEntity(pos) as? FishingPondMarkerBlockEntity
            if (blockEntity != null) {
                player.openMenu(
                    SimpleMenuProvider(
                        { containerId, inventory, _ ->
                            TradeBoxMenu(containerId, inventory, blockEntity)
                        },
                        Component.translatable("gui.ribbits_utilities.trade_box")
                    )
                ) { buffer ->
                    buffer.writeBlockPos(pos)
                    val selectedTrade = blockEntity.selectedTrade()
                    buffer.writeBoolean(selectedTrade != null)
                    if (selectedTrade != null) {
                        FishingPondTrade.STREAM_CODEC.encode(buffer, selectedTrade)
                    }
                    buffer.writeBoolean(false)
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }

    override fun <T : BlockEntity> getTicker(
        level: Level,
        state: BlockState,
        type: BlockEntityType<T>
    ): BlockEntityTicker<T>? {
        if (
            level.isClientSide ||
            !state.`is`(RibbitsUtilities.TRADE_BOX.get()) ||
            type !== RibbitsUtilities.FISHING_POND_MARKER.get()
        ) return null

        return BlockEntityTicker { tickLevel, tickPos, tickState, blockEntity ->
            if (blockEntity is FishingPondMarkerBlockEntity) {
                FishingPondMarkerBlockEntity.serverTick(tickLevel, tickPos, tickState, blockEntity)
            }
        }
    }
}
