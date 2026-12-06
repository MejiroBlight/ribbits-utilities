package mejiroblight.ribbits_utilities.item

import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandStructure
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.context.UseOnContext

class RibbitEggItem(properties: Properties) : Item(properties) {
    override fun useOn(context: UseOnContext): InteractionResult {
        val result = PerformanceStandStructure.tryBuild(context)
        return if (result == InteractionResult.PASS) {
            FishingPondStructure.tryBuild(context)
        } else {
            result
        }
    }
}
