package mejiroblight.ribbits_utilities.item;

import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandStructure;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class RibbitEggItem extends Item {
    public RibbitEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult performanceStandResult = PerformanceStandStructure.tryBuild(context);
        return performanceStandResult == InteractionResult.PASS
                ? FishingPondStructure.tryBuild(context)
                : performanceStandResult;
    }
}
