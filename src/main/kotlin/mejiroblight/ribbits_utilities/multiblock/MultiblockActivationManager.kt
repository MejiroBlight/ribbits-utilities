package mejiroblight.ribbits_utilities.multiblock

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import mejiroblight.ribbits_utilities.RibbitsUtilities
import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandStructure
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener
import net.minecraft.tags.TagKey
import net.minecraft.util.GsonHelper
import net.minecraft.util.profiling.ProfilerFiller
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.UseOnContext

class MultiblockActivationManager : SimpleJsonResourceReloadListener(GSON, DIRECTORY) {
    override fun apply(
        resources: Map<ResourceLocation, JsonElement>,
        resourceManager: ResourceManager,
        profiler: ProfilerFiller
    ) {
        val loaded = HashMap<ResourceLocation, List<Requirement>>()
        resources.forEach { (id, element) ->
            loaded[id] = parseRequirements(id, GsonHelper.convertToJsonObject(element, "multiblock activation"))
        }
        requirementsByStructure = loaded
        RibbitsUtilities.LOGGER.info("Loaded {} multiblock activation requirements", loaded.size)
    }

    companion object {
        private const val DIRECTORY = "multiblock_activations"
        private val GSON = Gson()
        private val FISHING_POND = ResourceLocation.fromNamespaceAndPath(RibbitsUtilities.MODID, "fishing_pond")
        private val PERFORMANCE_STAND = ResourceLocation.fromNamespaceAndPath(RibbitsUtilities.MODID, "performance_stand")

        @Volatile
        private var requirementsByStructure: Map<ResourceLocation, List<Requirement>> = emptyMap()

        @JvmStatic
        fun tryActivate(context: UseOnContext): InteractionResult {
            val structure = when {
                PerformanceStandStructure.matches(context) -> PERFORMANCE_STAND
                FishingPondStructure.matches(context) -> FISHING_POND
                else -> return InteractionResult.PASS
            }
            if (context.level.isClientSide) return InteractionResult.SUCCESS

            val player = context.player ?: return InteractionResult.FAIL
            val requirements = requirementsByStructure[structure]
            if (requirements == null) {
                RibbitsUtilities.LOGGER.error("No multiblock activation data loaded for {}", structure)
                player.displayClientMessage(Component.translatable("message.ribbits_utilities.activation_unavailable"), true)
                return InteractionResult.FAIL
            }
            val plan = createPlan(player, requirements)
            if (plan == null) {
                player.displayClientMessage(Component.translatable("message.ribbits_utilities.activation_missing_items"), true)
                return InteractionResult.FAIL
            }

            val consumedItems = plan.consume(player)
                ?: run {
                    player.displayClientMessage(Component.translatable("message.ribbits_utilities.activation_missing_items"), true)
                    return InteractionResult.FAIL
                }
            val result = if (structure == PERFORMANCE_STAND) {
                PerformanceStandStructure.tryBuild(context, consumedItems)
            } else {
                FishingPondStructure.tryBuild(context, consumedItems)
            }
            if (result != InteractionResult.SUCCESS) plan.refund(player, consumedItems)
            return result
        }

        private fun createPlan(player: Player, requirements: List<Requirement>): ConsumptionPlan? {
            val inventory = player.inventory
            val remainingCounts = IntArray(inventory.containerSize) { inventory.getItem(it).count }
            val removals = ArrayList<Removal>()

            for (requirement in requirements) {
                var needed = requirement.count
                for (slot in 0 until inventory.containerSize) {
                    val stack = inventory.getItem(slot)
                    if (remainingCounts[slot] == 0 || !requirement.matches(stack)) continue
                    val taken = minOf(needed, remainingCounts[slot])
                    removals.add(Removal(slot, stack.copyWithCount(taken)))
                    remainingCounts[slot] -= taken
                    needed -= taken
                    if (needed == 0) break
                }
                if (needed > 0) return null
            }
            return ConsumptionPlan(removals)
        }

        private fun parseRequirements(id: ResourceLocation, json: JsonObject): List<Requirement> {
            val jsonRequirements = GsonHelper.getAsJsonArray(json, "requirements")
            if (jsonRequirements.isEmpty) {
                throw JsonParseException("Multiblock activation requirements cannot be empty: $id")
            }
            return jsonRequirements.map { element ->
                val requirement = GsonHelper.convertToJsonObject(element, "activation requirement")
                val hasItem = requirement.has("item")
                val hasTag = requirement.has("tag")
                if (hasItem == hasTag) {
                    throw JsonParseException("Activation requirement must define exactly one of item or tag: $id")
                }
                val item = if (hasItem) {
                    val itemId = parseId(GsonHelper.getAsString(requirement, "item"), id)
                    BuiltInRegistries.ITEM.get(itemId).takeUnless { it === net.minecraft.world.item.Items.AIR }
                        ?: throw JsonParseException("Unknown activation item $itemId in $id")
                } else null
                val tag = if (hasTag) {
                    TagKey.create(
                        Registries.ITEM,
                        parseId(GsonHelper.getAsString(requirement, "tag"), id)
                    )
                } else null
                val count = GsonHelper.getAsInt(requirement, "count", 1)
                if (count < 1) throw JsonParseException("Invalid activation item count in $id: $count")
                Requirement(item, tag, count)
            }
        }

        private fun parseId(value: String, dataId: ResourceLocation): ResourceLocation =
            ResourceLocation.tryParse(value)
                ?: throw JsonParseException("Invalid resource location '$value' in $dataId")

        private data class Requirement(
            val item: Item?,
            val tag: TagKey<Item>?,
            val count: Int
        ) {
            fun matches(stack: ItemStack): Boolean =
                !stack.isEmpty && (item?.let { stack.`is`(it) } ?: tag?.let { stack.`is`(it) } == true)
        }

        private data class Removal(val slot: Int, val stack: ItemStack)

        private class ConsumptionPlan(private val removals: List<Removal>) {
            fun consume(player: Player): List<ItemStack>? {
                val inventory = player.inventory
                val requiredCounts = HashMap<Int, Int>()
                for (removal in removals) {
                    val current = inventory.getItem(removal.slot)
                    if (current.isEmpty || !ItemStack.isSameItemSameComponents(current, removal.stack)) return null
                    requiredCounts[removal.slot] =
                        (requiredCounts[removal.slot] ?: 0) + removal.stack.count
                }
                if (requiredCounts.any { (slot, count) -> inventory.getItem(slot).count < count }) return null
                if (player.abilities.instabuild) return emptyList()

                return removals.map { removal ->
                    inventory.removeItem(removal.slot, removal.stack.count)
                }
            }

            fun refund(player: Player, stacks: List<ItemStack>) {
                if (player.abilities.instabuild) return
                stacks.forEach { stack ->
                    val remainder = stack.copy()
                    player.inventory.add(remainder)
                    if (!remainder.isEmpty) player.drop(remainder, false)
                }
            }
        }
    }
}
