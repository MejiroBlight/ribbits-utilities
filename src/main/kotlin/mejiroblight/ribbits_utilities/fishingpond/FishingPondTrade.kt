package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.trading.ItemCost
import net.minecraft.world.item.trading.MerchantOffer
import java.util.Optional

class FishingPondTrade(
    id: ResourceLocation,
    requirements: List<Requirement>,
    result: ItemStack,
    durationTicks: Int
) {
    private val tradeId = id
    private val tradeRequirements = requirements.map { it.copyRequirement() }
    private val tradeResult = result.copy()
    private val tradeDurationTicks = durationTicks

    init {
        require(requirements.isNotEmpty() && requirements.size <= MAX_INGREDIENTS) {
            "A pond trade must have between 1 and 9 ingredients"
        }
        require(!result.isEmpty && durationTicks in 1..Short.MAX_VALUE.toInt()) {
            "Invalid pond trade result or duration"
        }
    }

    fun id(): ResourceLocation = tradeId

    fun requirements(): List<Requirement> = tradeRequirements.map { it.copyRequirement() }

    fun result(): ItemStack = tradeResult.copy()

    fun durationTicks(): Int = tradeDurationTicks

    fun save(registries: HolderLookup.Provider): CompoundTag {
        val tag = CompoundTag()
        tag.putString("id", tradeId.toString())
        tag.putInt("duration_ticks", tradeDurationTicks)
        tag.put("result", tradeResult.save(registries))

        val ingredients = ListTag()
        for (requirement in tradeRequirements) {
            val ingredient = CompoundTag()
            ingredient.put("item", requirement.item().save(registries))
            ingredient.putInt("count", requirement.count())
            ingredients.add(ingredient)
        }
        tag.put("ingredients", ingredients)
        return tag
    }

    class Requirement(item: ItemStack, private val ingredientCount: Int) {
        private val ingredient = item.copy()

        init {
            require(!item.isEmpty && ingredientCount in 1..item.maxStackSize) {
                "Invalid fishing pond trade ingredient"
            }
        }

        fun item(): ItemStack = ingredient

        fun count(): Int = ingredientCount

        fun copyRequirement(): Requirement = Requirement(ingredient, ingredientCount)

        companion object {
            @JvmStatic
            fun fromCost(cost: ItemCost): Requirement = Requirement(cost.itemStack, cost.count)
        }
    }

    companion object {
        const val MAX_INGREDIENTS = 9
        const val DEFAULT_DURATION_TICKS = 100

        @JvmField
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, FishingPondTrade> =
            StreamCodec.of(::write, ::read)

        @JvmStatic
        fun fromMerchantOffer(id: ResourceLocation, offer: MerchantOffer): FishingPondTrade {
            val requirements = ArrayList<Requirement>()
            requirements.add(Requirement.fromCost(offer.itemCostA))
            offer.itemCostB.ifPresent { cost -> requirements.add(Requirement.fromCost(cost)) }
            return FishingPondTrade(id, requirements, offer.result, DEFAULT_DURATION_TICKS)
        }

        @JvmStatic
        fun load(tag: CompoundTag, registries: HolderLookup.Provider): Optional<FishingPondTrade> =
            try {
                val id = ResourceLocation.parse(tag.getString("id"))
                val result = ItemStack.parse(registries, tag.getCompound("result")).orElse(ItemStack.EMPTY)
                val ingredients = tag.getList("ingredients", CompoundTag.TAG_COMPOUND.toInt())
                val requirements = ArrayList<Requirement>(ingredients.size)
                for (index in 0 until ingredients.size) {
                    val ingredient = ingredients.getCompound(index)
                    val item = ItemStack.parse(registries, ingredient.getCompound("item")).orElse(ItemStack.EMPTY)
                    requirements.add(Requirement(item, ingredient.getInt("count")))
                }
                Optional.of(FishingPondTrade(id, requirements, result, tag.getInt("duration_ticks")))
            } catch (exception: IllegalArgumentException) {
                RibbitsUtilities.LOGGER.error("Failed to load saved fishing pond trade", exception)
                Optional.empty()
            }

        private fun write(buffer: RegistryFriendlyByteBuf, trade: FishingPondTrade) {
            buffer.writeResourceLocation(trade.tradeId)
            buffer.writeVarInt(trade.tradeDurationTicks)
            buffer.writeVarInt(trade.tradeRequirements.size)
            trade.tradeRequirements.forEach { requirement ->
                ItemStack.STREAM_CODEC.encode(buffer, requirement.item())
                buffer.writeVarInt(requirement.count())
            }
            ItemStack.STREAM_CODEC.encode(buffer, trade.tradeResult)
        }

        private fun read(buffer: RegistryFriendlyByteBuf): FishingPondTrade {
            val id = buffer.readResourceLocation()
            val durationTicks = buffer.readVarInt()
            val ingredientCount = buffer.readVarInt()
            require(ingredientCount in 1..MAX_INGREDIENTS) {
                "Invalid pond trade ingredient count: $ingredientCount"
            }

            val requirements = ArrayList<Requirement>(ingredientCount)
            repeat(ingredientCount) {
                requirements.add(
                    Requirement(
                        ItemStack.STREAM_CODEC.decode(buffer),
                        buffer.readVarInt()
                    )
                )
            }
            return FishingPondTrade(
                id,
                requirements,
                ItemStack.STREAM_CODEC.decode(buffer),
                durationTicks
            )
        }
    }
}
