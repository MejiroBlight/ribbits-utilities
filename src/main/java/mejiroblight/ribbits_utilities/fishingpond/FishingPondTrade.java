package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.ItemCost;

public final class FishingPondTrade {
    public static final int MAX_INGREDIENTS = 9;
    public static final int DEFAULT_DURATION_TICKS = 100;
    public static final StreamCodec<RegistryFriendlyByteBuf, FishingPondTrade> STREAM_CODEC = StreamCodec.of(
            FishingPondTrade::write,
            FishingPondTrade::read);

    private final ResourceLocation id;
    private final List<Requirement> requirements;
    private final ItemStack result;
    private final int durationTicks;

    public FishingPondTrade(
            ResourceLocation id, List<Requirement> requirements, ItemStack result, int durationTicks) {
        if (requirements.isEmpty() || requirements.size() > MAX_INGREDIENTS) {
            throw new IllegalArgumentException("A pond trade must have between 1 and 9 ingredients");
        }
        if (result.isEmpty() || durationTicks < 1 || durationTicks > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid pond trade result or duration");
        }

        this.id = id;
        this.requirements = requirements.stream().map(Requirement::copy).toList();
        this.result = result.copy();
        this.durationTicks = durationTicks;
    }

    public static FishingPondTrade fromMerchantOffer(ResourceLocation id, MerchantOffer offer) {
        List<Requirement> requirements = new ArrayList<>();
        requirements.add(Requirement.fromCost(offer.getItemCostA()));
        offer.getItemCostB().ifPresent(cost -> requirements.add(Requirement.fromCost(cost)));
        return new FishingPondTrade(id, requirements, offer.getResult(), DEFAULT_DURATION_TICKS);
    }

    public ResourceLocation id() {
        return id;
    }

    public List<Requirement> requirements() {
        return requirements.stream().map(Requirement::copy).toList();
    }

    public ItemStack result() {
        return result.copy();
    }

    public int durationTicks() {
        return durationTicks;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id.toString());
        tag.putInt("duration_ticks", durationTicks);
        tag.put("result", result.save(registries));

        ListTag ingredients = new ListTag();
        for (Requirement requirement : requirements) {
            CompoundTag ingredient = new CompoundTag();
            ingredient.put("item", requirement.item().save(registries));
            ingredient.putInt("count", requirement.count());
            ingredients.add(ingredient);
        }
        tag.put("ingredients", ingredients);
        return tag;
    }

    public static Optional<FishingPondTrade> load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            ResourceLocation id = ResourceLocation.parse(tag.getString("id"));
            ItemStack result = ItemStack.parse(registries, tag.getCompound("result")).orElse(ItemStack.EMPTY);
            ListTag ingredients = tag.getList("ingredients", CompoundTag.TAG_COMPOUND);
            List<Requirement> requirements = new ArrayList<>(ingredients.size());
            for (int i = 0; i < ingredients.size(); i++) {
                CompoundTag ingredient = ingredients.getCompound(i);
                ItemStack item = ItemStack.parse(registries, ingredient.getCompound("item")).orElse(ItemStack.EMPTY);
                requirements.add(new Requirement(item, ingredient.getInt("count")));
            }
            return Optional.of(new FishingPondTrade(id, requirements, result, tag.getInt("duration_ticks")));
        } catch (IllegalArgumentException exception) {
            RibbitsUtilities.LOGGER.error("Failed to load saved fishing pond trade", exception);
            return Optional.empty();
        }
    }

    private static void write(RegistryFriendlyByteBuf buffer, FishingPondTrade trade) {
        buffer.writeResourceLocation(trade.id);
        buffer.writeVarInt(trade.durationTicks);
        buffer.writeVarInt(trade.requirements.size());
        for (Requirement requirement : trade.requirements) {
            ItemStack.STREAM_CODEC.encode(buffer, requirement.item());
            buffer.writeVarInt(requirement.count());
        }
        ItemStack.STREAM_CODEC.encode(buffer, trade.result);
    }

    private static FishingPondTrade read(RegistryFriendlyByteBuf buffer) {
        ResourceLocation id = buffer.readResourceLocation();
        int durationTicks = buffer.readVarInt();
        int ingredientCount = buffer.readVarInt();
        if (ingredientCount < 1 || ingredientCount > MAX_INGREDIENTS) {
            throw new IllegalArgumentException("Invalid pond trade ingredient count: " + ingredientCount);
        }

        List<Requirement> requirements = new ArrayList<>(ingredientCount);
        for (int i = 0; i < ingredientCount; i++) {
            requirements.add(new Requirement(
                    ItemStack.STREAM_CODEC.decode(buffer),
                    buffer.readVarInt()));
        }
        return new FishingPondTrade(id, requirements, ItemStack.STREAM_CODEC.decode(buffer), durationTicks);
    }

    public record Requirement(ItemStack item, int count) {
        public Requirement {
            if (item.isEmpty() || count < 1 || count > item.getMaxStackSize()) {
                throw new IllegalArgumentException("Invalid fishing pond trade ingredient");
            }
            item = item.copyWithCount(1);
        }

        private Requirement copy() {
            return new Requirement(item, count);
        }

        private static Requirement fromCost(ItemCost cost) {
            return new Requirement(cost.itemStack(), cost.count());
        }
    }
}
