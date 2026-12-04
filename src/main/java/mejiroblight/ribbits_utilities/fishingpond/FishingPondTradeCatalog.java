package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonArray;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;

public final class FishingPondTradeCatalog extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final FishingPondTrade DEFAULT_TRADE = new FishingPondTrade(
            ResourceLocation.fromNamespaceAndPath("ribbits_utilities", "amethyst_charcoal_to_coal"),
            List.of(
                    new FishingPondTrade.Requirement(new ItemStack(Items.AMETHYST_SHARD), 1),
                    new FishingPondTrade.Requirement(new ItemStack(Items.CHARCOAL), 8)),
            new ItemStack(Items.COAL, 8),
            FishingPondTrade.DEFAULT_DURATION_TICKS);
    private static volatile List<FishingPondTrade> dataPackTrades = List.of();
    private static volatile List<FishingPondTrade> kubeJsTrades = List.of();
    private static volatile Set<ResourceLocation> removedTradeIds = Set.of();
    private static volatile boolean defaultTradeEnabled = true;
    private static volatile boolean ribbitTradesEnabled = true;

    public FishingPondTradeCatalog() {
        super(GSON, "fishing_pond_trades");
    }

    static List<FishingPondTrade> getTrades(FishingPondRibbitEntity ribbit) {
        Map<ResourceLocation, FishingPondTrade> trades = new LinkedHashMap<>();
        if (defaultTradeEnabled) {
            trades.put(DEFAULT_TRADE.id(), DEFAULT_TRADE);
        }
        if (ribbitTradesEnabled) {
            MerchantOffers offers = ribbit.getOffers();
            for (int i = 0; i < offers.size(); i++) {
                FishingPondTrade trade = FishingPondTrade.fromMerchantOffer(
                        ResourceLocation.fromNamespaceAndPath("ribbits", "fisherman_offer_" + i),
                        offers.get(i));
                trades.put(trade.id(), trade);
            }
        }
        for (FishingPondTrade trade : dataPackTrades) {
            trades.put(trade.id(), trade);
        }
        for (FishingPondTrade trade : kubeJsTrades) {
            trades.put(trade.id(), trade);
        }
        removedTradeIds.forEach(trades::remove);
        return List.copyOf(trades.values());
    }

    public static synchronized void registerKubeJSTrade(
            String id, int durationTicks, ItemStack result, ItemStack... ingredients) {
        ResourceLocation tradeId = ResourceLocation.parse(id);
        if (result == null || result.isEmpty()) {
            throw new IllegalArgumentException("Fishing pond trade result must not be empty");
        }
        if (ingredients == null || ingredients.length == 0 || ingredients.length > FishingPondTrade.MAX_INGREDIENTS) {
            throw new IllegalArgumentException(
                    "A fishing pond trade must have between 1 and " + FishingPondTrade.MAX_INGREDIENTS
                            + " ingredients");
        }

        List<FishingPondTrade.Requirement> requirements = new ArrayList<>(ingredients.length);
        for (ItemStack ingredient : ingredients) {
            if (ingredient == null || ingredient.isEmpty()) {
                throw new IllegalArgumentException("Fishing pond trade ingredients must not be empty");
            }
            requirements.add(new FishingPondTrade.Requirement(ingredient, ingredient.getCount()));
        }
        FishingPondTrade trade = new FishingPondTrade(tradeId, requirements, result, durationTicks);

        Map<ResourceLocation, FishingPondTrade> updatedTrades = new LinkedHashMap<>();
        for (FishingPondTrade existingTrade : kubeJsTrades) {
            updatedTrades.put(existingTrade.id(), existingTrade);
        }
        updatedTrades.put(trade.id(), trade);
        kubeJsTrades = List.copyOf(updatedTrades.values());

        Set<ResourceLocation> updatedRemovedIds = new LinkedHashSet<>(removedTradeIds);
        updatedRemovedIds.remove(tradeId);
        removedTradeIds = Set.copyOf(updatedRemovedIds);
    }

    public static synchronized void removeKubeJSTrade(String id) {
        ResourceLocation tradeId = ResourceLocation.parse(id);
        kubeJsTrades = kubeJsTrades.stream()
                .filter(trade -> !trade.id().equals(tradeId))
                .toList();

        Set<ResourceLocation> updatedRemovedIds = new LinkedHashSet<>(removedTradeIds);
        updatedRemovedIds.add(tradeId);
        removedTradeIds = Set.copyOf(updatedRemovedIds);
    }

    public static synchronized void clearKubeJSTrades() {
        kubeJsTrades = List.of();
    }

    public static void setDefaultTradeEnabled(boolean enabled) {
        defaultTradeEnabled = enabled;
    }

    public static void setRibbitTradesEnabled(boolean enabled) {
        ribbitTradesEnabled = enabled;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, FishingPondTrade> loaded = new TreeMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            loaded.put(entry.getKey(), parseTrade(entry.getKey(), GsonHelper.convertToJsonObject(
                    entry.getValue(), "fishing pond trade")));
        }
        dataPackTrades = List.copyOf(loaded.values());
        RibbitsUtilities.LOGGER.info("Loaded {} custom fishing pond trades", dataPackTrades.size());
    }

    private static FishingPondTrade parseTrade(ResourceLocation id, JsonObject json) {
        ItemStack result = parseStack(GsonHelper.getAsJsonObject(json, "result"));
        JsonArray ingredientsJson = GsonHelper.getAsJsonArray(json, "ingredients");
        if (ingredientsJson.isEmpty() || ingredientsJson.size() > FishingPondTrade.MAX_INGREDIENTS) {
            throw new JsonParseException("Fishing pond trade must have between 1 and 9 ingredients: " + id);
        }

        List<FishingPondTrade.Requirement> ingredients = new ArrayList<>(ingredientsJson.size());
        for (JsonElement element : ingredientsJson) {
            JsonObject ingredient = GsonHelper.convertToJsonObject(element, "ingredient");
            ItemStack item = parseStack(ingredient);
            ingredients.add(new FishingPondTrade.Requirement(item, item.getCount()));
        }

        return new FishingPondTrade(
                id,
                ingredients,
                result,
                GsonHelper.getAsInt(json, "duration_ticks"));
    }

    private static ItemStack parseStack(JsonObject json) {
        ResourceLocation itemId = ResourceLocation.tryParse(GsonHelper.getAsString(json, "item"));
        if (itemId == null) {
            throw new JsonParseException("Invalid item ID in fishing pond trade");
        }
        Item item = BuiltInRegistries.ITEM.get(itemId);
        if (item == Items.AIR) {
            throw new JsonParseException("Unknown item in fishing pond trade: " + itemId);
        }

        int count = GsonHelper.getAsInt(json, "count", 1);
        if (count < 1 || count > item.getDefaultMaxStackSize()) {
            throw new JsonParseException("Invalid item count for fishing pond trade: " + itemId);
        }
        return new ItemStack(item, count);
    }
}
