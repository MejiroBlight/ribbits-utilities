package mejiroblight.ribbits_utilities;

import mejiroblight.ribbits_utilities.fishingpond.FishingPondMarkerBlock;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondMarkerBlockEntity;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondTradeCatalog;
import mejiroblight.ribbits_utilities.fishingpond.PondTradeSelectionMenu;
import mejiroblight.ribbits_utilities.fishingpond.TradeBoxMenu;
import mejiroblight.ribbits_utilities.item.RibbitEggItem;
import mejiroblight.ribbits_utilities.music.MaracaTriggeredMusicGoal;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandBarrelBlock;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandBlockEntity;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandFuelMenu;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandNoteBlock;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandSettingsMenu;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandStructure;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.yungnickyoung.minecraft.ribbits.data.RibbitProfession;
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;
import com.yungnickyoung.minecraft.ribbits.entity.trade.ItemListing;
import com.yungnickyoung.minecraft.ribbits.module.RibbitProfessionModule;
import com.yungnickyoung.minecraft.ribbits.module.RibbitTradeModule;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(RibbitsUtilities.MODID)
public class RibbitsUtilities {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "ribbits_utilities";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation MARACA_ID = ResourceLocation.fromNamespaceAndPath("ribbits", "maraca");
    private static final long MARACA_HOLD_TICKS = 60;
    private static final double MARACA_RANGE = 8.0D;

    private final Map<UUID, Long> maracaHoldStarts = new HashMap<>();
    private final Set<UUID> triggeredMaracaHolds = new HashSet<>();

    public static boolean isUsingMaraca(Player player) {
        return player.isUsingItem()
                && player.getUseItem().is(BuiltInRegistries.ITEM.get(MARACA_ID));
    }

    // Create a Deferred Register to hold Blocks which will all be registered under the "ribbits_utilities" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);

    public static final DeferredBlock<FishingPondMarkerBlock> TRADE_BOX = BLOCKS.register("trade_box",
            () -> new FishingPondMarkerBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD)));
    public static final DeferredBlock<PerformanceStandBarrelBlock> PERFORMANCE_STAND_BARREL =
            BLOCKS.register("performance_stand_barrel",
                    () -> new PerformanceStandBarrelBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BARREL)));
    public static final DeferredBlock<PerformanceStandNoteBlock> PERFORMANCE_STAND_NOTE_BLOCK =
            BLOCKS.register("performance_stand_note_block",
                    () -> new PerformanceStandNoteBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NOTE_BLOCK)));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FishingPondMarkerBlockEntity>> FISHING_POND_MARKER =
            BLOCK_ENTITY_TYPES.register("fishing_pond_marker",
                    () -> BlockEntityType.Builder.of(FishingPondMarkerBlockEntity::new, TRADE_BOX.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PerformanceStandBlockEntity>> PERFORMANCE_STAND_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("performance_stand",
            () -> BlockEntityType.Builder.of(PerformanceStandBlockEntity::new,
                    PERFORMANCE_STAND_BARREL.get()).build(null));

    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<RibbitEntity>> POND_FISHERMAN_RIBBIT =
            ENTITY_TYPES.register("pond_fisherman_ribbit",
                    () -> EntityType.Builder.<RibbitEntity>of(FishingPondRibbitEntity::new, MobCategory.CREATURE)
                            .sized(0.5F, 0.75F)
                            .build("pond_fisherman_ribbit"));
    public static final DeferredHolder<EntityType<?>, EntityType<RibbitEntity>> PERFORMANCE_STAND_RIBBIT =
            ENTITY_TYPES.register("performance_stand_ribbit",
                    () -> EntityType.Builder.<RibbitEntity>of(PerformanceStandRibbitEntity::new, MobCategory.CREATURE)
                            .sized(0.5F, 0.75F)
                            .build("performance_stand_ribbit"));

    private static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<PondTradeSelectionMenu>> POND_TRADE_MENU =
            MENU_TYPES.register("pond_trade_selection",
                    () -> new MenuType<>((IContainerFactory<PondTradeSelectionMenu>) PondTradeSelectionMenu::new,
                            FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<TradeBoxMenu>> TRADE_BOX_MENU =
            MENU_TYPES.register("trade_box",
                    () -> new MenuType<>((IContainerFactory<TradeBoxMenu>) TradeBoxMenu::new,
                            FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PerformanceStandFuelMenu>> PERFORMANCE_STAND_FUEL_MENU =
            MENU_TYPES.register("performance_stand_fuel",
                    () -> new MenuType<>((IContainerFactory<PerformanceStandFuelMenu>) PerformanceStandFuelMenu::new,
                            FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PerformanceStandSettingsMenu>> PERFORMANCE_STAND_SETTINGS_MENU =
            MENU_TYPES.register("performance_stand_settings",
                    () -> new MenuType<>((IContainerFactory<PerformanceStandSettingsMenu>) PerformanceStandSettingsMenu::new,
                            FeatureFlags.DEFAULT_FLAGS));

    // Create a Deferred Register to hold Items which will all be registered under the "ribbits_utilities" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "ribbits_utilities" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredItem<Item> RIBBIT_EGG = ITEMS.register("ribbit_egg",
            () -> new RibbitEggItem(new Item.Properties()));

    // Creates a creative tab with the id "ribbits_utilities:example_tab" for the example item, that is placed after the combat tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("main_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ribbits_utilities")) //The language key for the title of your CreativeModeTab
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> RIBBIT_EGG.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(RIBBIT_EGG.get()); // Add the ribbit egg to the tab. For your own tabs, this method is preferred over the event
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public RibbitsUtilities(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerEntityAttributes);

        // Register the Deferred Register to the mod event bus so blocks get registered
        BLOCKS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want this class to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(POND_FISHERMAN_RIBBIT.get(), RibbitEntity.createRibbitAttributes().build());
        event.put(PERFORMANCE_STAND_RIBBIT.get(), RibbitEntity.createRibbitAttributes().build());
    }

    @SubscribeEvent
    public void addReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new FishingPondTradeCatalog());
    }

    @SubscribeEvent
    public void addMaracaMusicGoal(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getEntity() instanceof RibbitEntity ribbit)
                || ribbit instanceof FishingPondRibbitEntity
                || ribbit instanceof PerformanceStandRibbitEntity) {
            return;
        }

        getOrAddMaracaMusicGoal(ribbit);
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        UUID playerId = player.getUUID();
        if (!isUsingMaraca(player)) {
            maracaHoldStarts.remove(playerId);
            triggeredMaracaHolds.remove(playerId);
            return;
        }

        var nearbyRibbits = level.getEntitiesOfClass(
                RibbitEntity.class, player.getBoundingBox().inflate(MARACA_RANGE),
                ribbit -> !(ribbit instanceof FishingPondRibbitEntity)
                        && !(ribbit instanceof PerformanceStandRibbitEntity)
                        && ribbit.distanceToSqr(player) <= MARACA_RANGE * MARACA_RANGE);
        if (nearbyRibbits.isEmpty()) {
            maracaHoldStarts.remove(playerId);
            triggeredMaracaHolds.remove(playerId);
            return;
        }

        long gameTime = level.getGameTime();
        long startTime = maracaHoldStarts.computeIfAbsent(playerId, ignored -> gameTime);
        if (gameTime - startTime < MARACA_HOLD_TICKS || triggeredMaracaHolds.contains(playerId)) {
            return;
        }

        for (RibbitEntity ribbit : nearbyRibbits) {
            getOrAddMaracaMusicGoal(ribbit).requestMusic();
        }
        triggeredMaracaHolds.add(playerId);
    }

    private static MaracaTriggeredMusicGoal getOrAddMaracaMusicGoal(RibbitEntity ribbit) {
        for (WrappedGoal wrappedGoal : ribbit.goalSelector.getAvailableGoals()) {
            if (wrappedGoal.getGoal() instanceof MaracaTriggeredMusicGoal goal) {
                return goal;
            }
        }

        MaracaTriggeredMusicGoal goal = new MaracaTriggeredMusicGoal(ribbit);
        ribbit.goalSelector.addGoal(0, goal);
        return goal;
    }

    @SuppressWarnings("null")
    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            RibbitProfession merchant = RibbitProfessionModule.MERCHANT;
            ItemListing[] existingTrades = RibbitTradeModule.TRADES_BY_PROFESSION.get(merchant);
            if (existingTrades == null) {
                throw new IllegalStateException("Ribbits merchant trades are not initialized");
            }

            ItemListing[] updatedTrades = Arrays.copyOf(existingTrades, existingTrades.length + 1);
            updatedTrades[existingTrades.length] = (entity, random) -> new MerchantOffer(
                    new ItemCost(Items.AMETHYST_BLOCK, 32),
                    RIBBIT_EGG.get().getDefaultInstance(),
                    12,
                    0,
                    0.05F);
            RibbitTradeModule.TRADES_BY_PROFESSION.put(merchant, updatedTrades);
        });

        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }
    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        Level level = (Level) event.getLevel();
        boolean restored = FishingPondStructure.onBlockBroken(level, event.getPos(), event.getState());
        boolean performanceStandRestored =
                PerformanceStandStructure.onBlockBroken(level, event.getPos(), event.getState());
        if (restored && event.getState().is(TRADE_BOX.get())) {
            event.setCanceled(true);
        }
        if (performanceStandRestored
                && (event.getState().is(PERFORMANCE_STAND_BARREL.get())
                        || event.getState().is(PERFORMANCE_STAND_NOTE_BLOCK.get()))) {
            event.setCanceled(true);
        }
    }
}
