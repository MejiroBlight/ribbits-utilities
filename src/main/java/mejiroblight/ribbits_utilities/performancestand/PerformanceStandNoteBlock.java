package mejiroblight.ribbits_utilities.performancestand;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public class PerformanceStandNoteBlock extends NoteBlock {
    public PerformanceStandNoteBlock(Properties properties) {
        super(properties);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos fromPos, boolean isMoving) {
        boolean risingEdge = !state.getValue(POWERED) && level.hasNeighborSignal(pos);
        super.neighborChanged(state, level, pos, neighborBlock, fromPos, isMoving);
        if (risingEdge && !level.isClientSide) {
            PerformanceStandStructure.onRedstoneTriggered(level, pos);
        }
    }
}
