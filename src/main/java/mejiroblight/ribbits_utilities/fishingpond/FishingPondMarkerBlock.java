package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public class FishingPondMarkerBlock extends Block implements EntityBlock {
    public FishingPondMarkerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FishingPondMarkerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.is(RibbitsUtilities.TRADE_BOX.get())) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide
                && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof FishingPondMarkerBlockEntity blockEntity) {
            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inventory, menuPlayer) ->
                                    new TradeBoxMenu(containerId, inventory, blockEntity),
                            Component.translatable("gui.ribbits_utilities.trade_box")),
                    buffer -> {
                        buffer.writeBlockPos(pos);
                        FishingPondTrade selectedTrade = blockEntity.selectedTrade();
                        buffer.writeBoolean(selectedTrade != null);
                        if (selectedTrade != null) {
                            FishingPondTrade.STREAM_CODEC.encode(buffer, selectedTrade);
                        }
                        buffer.writeBoolean(false);
                    });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide
                || !state.is(RibbitsUtilities.TRADE_BOX.get())
                || type != RibbitsUtilities.FISHING_POND_MARKER.get()) {
            return null;
        }
        return (tickLevel, tickPos, tickState, blockEntity) -> {
            if (blockEntity instanceof FishingPondMarkerBlockEntity tradeBox) {
                FishingPondMarkerBlockEntity.serverTick(tickLevel, tickPos, tickState, tradeBox);
            }
        };
    }
}
