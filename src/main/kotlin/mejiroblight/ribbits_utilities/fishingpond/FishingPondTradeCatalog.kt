package mejiroblight.ribbits_utilities.fishingpond

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener
import net.minecraft.util.GsonHelper
import net.minecraft.util.profiling.ProfilerFiller
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.trading.MerchantOffers
import java.util.LinkedHashMap
import java.util.LinkedHashSet
import java.util.TreeMap

class FishingPondTradeCatalog : SimpleJsonResourceReloadListener(GSON, "fishing_pond_trades") {
    protected override fun apply(
        resources: Map<ResourceLocation, JsonElement>,
        resourceManager: ResourceManager,
        profiler: ProfilerFiller
    ) {
        val loaded = TreeMap<ResourceLocation, FishingPondTrade>()
        resources.forEach { (id, element) ->
            loaded[id] = parseTrade(
                id,
                GsonHelper.convertToJsonObject(element, "fishing pond trade")
            )
        }
        dataPackTrades = loaded.values.toList()
        RibbitsUtilities.LOGGER.info("Loaded {} custom fishing pond trades", dataPackTrades.size)
    }

    companion object {
        private val GSON = Gson()
        private val DEFAULT_TRADE = FishingPondTrade(
            ResourceLocation.fromNamespaceAndPath("ribbits_utilities", "amethyst_charcoal_to_coal"),
            listOf(
                FishingPondTrade.Requirement(ItemStack(Items.AMETHYST_SHARD), 1),
                FishingPondTrade.Requirement(ItemStack(Items.CHARCOAL), 8)
            ),
            ItemStack(Items.COAL, 8),
            FishingPondTrade.DEFAULT_DURATION_TICKS
        )

        @Volatile
        private var dataPackTrades: List<FishingPondTrade> = emptyList()

        @Volatile
        private var kubeJsTrades: List<FishingPondTrade> = emptyList()

        @Volatile
        private var removedTradeIds: Set<ResourceLocation> = emptySet()

        @Volatile
        private var defaultTradeEnabled = true

        @Volatile
        private var ribbitTradesEnabled = true

        @JvmStatic
        fun getTrades(ribbit: FishingPondRibbitEntity): List<FishingPondTrade> {
            val trades = LinkedHashMap<ResourceLocation, FishingPondTrade>()
            if (defaultTradeEnabled) trades[DEFAULT_TRADE.id()] = DEFAULT_TRADE
            if (ribbitTradesEnabled) {
                val offers: MerchantOffers = ribbit.offers
                for (index in 0 until offers.size) {
                    val trade = FishingPondTrade.fromMerchantOffer(
                        ResourceLocation.fromNamespaceAndPath("ribbits", "fisherman_offer_$index"),
                        offers[index]
                    )
                    trades[trade.id()] = trade
                }
            }
            dataPackTrades.forEach { trades[it.id()] = it }
            kubeJsTrades.forEach { trades[it.id()] = it }
            removedTradeIds.forEach(trades::remove)
            return trades.values.toList()
        }

        @JvmStatic
        @Synchronized
        fun registerKubeJSTrade(
            id: String,
            durationTicks: Int,
            result: ItemStack?,
            vararg ingredients: ItemStack?
        ) {
            val tradeId = ResourceLocation.parse(id)
            require(result != null && !result.isEmpty) {
                "Fishing pond trade result must not be empty"
            }
            require(ingredients.isNotEmpty() && ingredients.size <= FishingPondTrade.MAX_INGREDIENTS) {
                "A fishing pond trade must have between 1 and ${FishingPondTrade.MAX_INGREDIENTS} ingredients"
            }

            val requirements = ingredients.map { ingredient ->
                require(ingredient != null && !ingredient.isEmpty) {
                    "Fishing pond trade ingredients must not be empty"
                }
                FishingPondTrade.Requirement(ingredient, ingredient.count)
            }
            val trade = FishingPondTrade(tradeId, requirements, result, durationTicks)
            val updatedTrades = LinkedHashMap<ResourceLocation, FishingPondTrade>()
            kubeJsTrades.forEach { updatedTrades[it.id()] = it }
            updatedTrades[trade.id()] = trade
            kubeJsTrades = updatedTrades.values.toList()

            val updatedRemovedIds = LinkedHashSet(removedTradeIds)
            updatedRemovedIds.remove(tradeId)
            removedTradeIds = updatedRemovedIds.toSet()
        }

        @JvmStatic
        @Synchronized
        fun removeKubeJSTrade(id: String) {
            val tradeId = ResourceLocation.parse(id)
            kubeJsTrades = kubeJsTrades.filterNot { it.id() == tradeId }
            removedTradeIds = LinkedHashSet(removedTradeIds).apply { add(tradeId) }.toSet()
        }

        @JvmStatic
        @Synchronized
        fun clearKubeJSTrades() {
            kubeJsTrades = emptyList()
        }

        @JvmStatic
        fun setDefaultTradeEnabled(enabled: Boolean) {
            defaultTradeEnabled = enabled
        }

        @JvmStatic
        fun setRibbitTradesEnabled(enabled: Boolean) {
            ribbitTradesEnabled = enabled
        }

        private fun parseTrade(id: ResourceLocation, json: JsonObject): FishingPondTrade {
            val result = parseStack(GsonHelper.getAsJsonObject(json, "result"))
            val ingredientsJson: JsonArray = GsonHelper.getAsJsonArray(json, "ingredients")
            if (ingredientsJson.isEmpty || ingredientsJson.size() > FishingPondTrade.MAX_INGREDIENTS) {
                throw JsonParseException("Fishing pond trade must have between 1 and 9 ingredients: $id")
            }

            val ingredients = ingredientsJson.map { element ->
                val ingredient = GsonHelper.convertToJsonObject(element, "ingredient")
                val item = parseStack(ingredient)
                FishingPondTrade.Requirement(item, item.count)
            }
            return FishingPondTrade(
                id,
                ingredients,
                result,
                GsonHelper.getAsInt(json, "duration_ticks")
            )
        }

        private fun parseStack(json: JsonObject): ItemStack {
            val itemId = ResourceLocation.tryParse(GsonHelper.getAsString(json, "item"))
                ?: throw JsonParseException("Invalid item ID in fishing pond trade")
            val item: Item = BuiltInRegistries.ITEM.get(itemId)
            if (item === Items.AIR) {
                throw JsonParseException("Unknown item in fishing pond trade: $itemId")
            }

            val count = GsonHelper.getAsInt(json, "count", 1)
            if (count < 1 || count > item.defaultMaxStackSize) {
                throw JsonParseException("Invalid item count for fishing pond trade: $itemId")
            }
            return ItemStack(item, count)
        }
    }
}
