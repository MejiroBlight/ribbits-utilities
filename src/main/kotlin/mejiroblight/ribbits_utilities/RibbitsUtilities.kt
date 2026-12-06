package mejiroblight.ribbits_utilities

import mejiroblight.ribbits_utilities.fishingpond.FishingPondMarkerBlock
import mejiroblight.ribbits_utilities.fishingpond.FishingPondMarkerBlockEntity
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity
import mejiroblight.ribbits_utilities.fishingpond.FishingPondStructure
import mejiroblight.ribbits_utilities.fishingpond.FishingPondTradeCatalog
import mejiroblight.ribbits_utilities.fishingpond.PondTradeSelectionMenu
import mejiroblight.ribbits_utilities.fishingpond.TradeBoxMenu
import mejiroblight.ribbits_utilities.music.MaracaTriggeredMusicGoal
import mejiroblight.ribbits_utilities.multiblock.MultiblockActivationManager
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandBlockEntity
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandNoteBlock
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandSettingsMenu
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandStructure
import com.mojang.logging.LogUtils
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.ai.goal.WrappedGoal
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.MapColor
import net.neoforged.bus.api.IEventBus
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.AddReloadListenerEvent
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import net.neoforged.neoforge.event.server.ServerStartingEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.network.IContainerFactory
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister
import org.slf4j.Logger
import java.util.HashMap
import java.util.HashSet
import java.util.UUID
import java.util.function.Supplier

@Mod(RibbitsUtilities.MODID)
class RibbitsUtilities(modEventBus: IEventBus, modContainer: ModContainer) {
    private val maracaHoldStarts = HashMap<UUID, Long>()
    private val triggeredMaracaHolds = HashSet<UUID>()
    private val pendingMaracaMasters = HashMap<UUID, UUID>()

    init {
        modEventBus.addListener(this::commonSetup)
        modEventBus.addListener(this::registerEntityAttributes)
        BLOCKS.register(modEventBus)
        BLOCK_ENTITY_TYPES.register(modEventBus)
        ENTITY_TYPES.register(modEventBus)
        MENU_TYPES.register(modEventBus)
        CREATIVE_MODE_TABS.register(modEventBus)
        FishingPondStructure.registerMultiblockHandlers()
        PerformanceStandStructure.registerMultiblockHandlers()
        NeoForge.EVENT_BUS.register(this)
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC)
    }

    private fun registerEntityAttributes(event: EntityAttributeCreationEvent) {
        event.put(POND_FISHERMAN_RIBBIT.get(), RibbitEntity.createRibbitAttributes().build())
        event.put(PERFORMANCE_STAND_RIBBIT.get(), RibbitEntity.createRibbitAttributes().build())
    }

    @SubscribeEvent
    fun addReloadListeners(event: AddReloadListenerEvent) {
        event.addListener(FishingPondTradeCatalog())
        event.addListener(MultiblockActivationManager())
    }

    @SubscribeEvent
    fun addMaracaMusicGoal(event: EntityJoinLevelEvent) {
        if (event.level.isClientSide ||
            event.entity !is RibbitEntity ||
            event.entity is FishingPondRibbitEntity ||
            event.entity is PerformanceStandRibbitEntity
        ) return
        getOrAddMaracaMusicGoal(event.entity as RibbitEntity)
    }

    @SubscribeEvent
    fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity
        val level = player.level() as? ServerLevel ?: return
        val playerId = player.uuid
        if (!isUsingMaraca(player)) {
            maracaHoldStarts.remove(playerId)
            triggeredMaracaHolds.remove(playerId)
            pendingMaracaMasters.remove(playerId)
            return
        }
        val nearbyRibbits = level.getEntitiesOfClass(
            RibbitEntity::class.java,
            player.boundingBox.inflate(MARACA_RANGE)
        ) { ribbit ->
            ribbit.isAlive &&
                !ribbit.isNoAi &&
                !ribbit.isUmbrellaFalling &&
                !ribbit.isDeadOrDying &&
                ribbit.distanceToSqr(player) <= MARACA_RANGE * MARACA_RANGE
        }
        if (nearbyRibbits.isEmpty()) {
            maracaHoldStarts.remove(playerId)
            triggeredMaracaHolds.remove(playerId)
            pendingMaracaMasters.remove(playerId)
            return
        }
        val gameTime = level.gameTime
        val startTime = maracaHoldStarts.getOrPut(playerId) { gameTime }
        if (gameTime - startTime < MARACA_HOLD_TICKS || playerId in triggeredMaracaHolds) return

        val pendingMaster = pendingMaracaMasters[playerId]
            ?.let { level.getEntity(it) as? RibbitEntity }
            ?.takeIf { it in nearbyRibbits && it.isAlive }
        val activeMaster = nearbyRibbits.firstOrNull {
            it.playingInstrument && it.masterRibbit === it && !it.isBandFull
        }
        val master = pendingMaster?.takeIf {
            !it.playingInstrument || (it.masterRibbit === it && !it.isBandFull)
        } ?: activeMaster

        if (master == null) {
            val newMaster = nearbyRibbits.firstOrNull { !it.playingInstrument } ?: return
            pendingMaracaMasters[playerId] = newMaster.uuid
            requestMaracaMusic(newMaster, null)
            return
        }

        if (!master.playingInstrument) {
            requestMaracaMusic(master, null)
            return
        }

        nearbyRibbits
            .filter { it !== master && !it.playingInstrument }
            .forEach { requestMaracaMusic(it, master) }
        pendingMaracaMasters.remove(playerId)
        triggeredMaracaHolds.add(playerId)
    }

    @SubscribeEvent
    fun onMaracaUseOnAmethyst(event: PlayerInteractEvent.RightClickBlock) {
        val player = event.entity
        if (!player.isShiftKeyDown ||
            !event.itemStack.`is`(BuiltInRegistries.ITEM.get(MARACA_ID)) ||
            !event.level.getBlockState(event.pos).`is`(Blocks.AMETHYST_BLOCK)
        ) return

        val result = MultiblockActivationManager.tryActivate(
            UseOnContext(player, event.hand, event.hitVec)
        )
        if (result != InteractionResult.PASS) {
            event.setCancellationResult(result)
            event.isCanceled = true
        }
    }

    private fun requestMaracaMusic(ribbit: RibbitEntity, master: RibbitEntity?) {
        when (ribbit) {
            is FishingPondRibbitEntity -> ribbit.requestMaracaMusic(master)
            is PerformanceStandRibbitEntity -> ribbit.requestMaracaMusic(master)
            else -> getOrAddMaracaMusicGoal(ribbit).requestMusic(master)
        }
    }

    @SubscribeEvent
    fun onServerStarting(event: ServerStartingEvent) {
        LOGGER.info("HELLO from server starting")
    }

    private fun commonSetup(event: FMLCommonSetupEvent) {
        LOGGER.info("HELLO FROM COMMON SETUP")
        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT))
        }
        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt())
        Config.ITEM_STRINGS.get().forEach { LOGGER.info("ITEM >> {}", it) }
    }

    companion object {
        const val MODID = "ribbits_utilities"
        @JvmField val LOGGER: Logger = LogUtils.getLogger()
        private val MARACA_ID = ResourceLocation.fromNamespaceAndPath("ribbits", "maraca")
        private const val MARACA_HOLD_TICKS = 60L
        private const val MARACA_RANGE = 8.0

        @JvmStatic
        fun isUsingMaraca(player: Player): Boolean =
            player.isUsingItem && player.useItem.`is`(BuiltInRegistries.ITEM.get(MARACA_ID))

        @JvmField
        val BLOCKS = DeferredRegister.createBlocks(MODID)

        @JvmField
        val TRADE_BOX: DeferredBlock<FishingPondMarkerBlock> = BLOCKS.register(
            "trade_box",
            Supplier {
                FishingPondMarkerBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)
                )
            }
        )

        @JvmField
        val PERFORMANCE_STAND_NOTE_BLOCK: DeferredBlock<PerformanceStandNoteBlock> =
            BLOCKS.register("performance_stand_note_block", Supplier {
                PerformanceStandNoteBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NOTE_BLOCK))
            })

        private val BLOCK_ENTITY_TYPES: DeferredRegister<BlockEntityType<*>> =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID)

        @JvmField
        val FISHING_POND_MARKER: DeferredHolder<BlockEntityType<*>, BlockEntityType<FishingPondMarkerBlockEntity>> =
            BLOCK_ENTITY_TYPES.register("fishing_pond_marker", Supplier {
                BlockEntityType.Builder.of(::FishingPondMarkerBlockEntity, TRADE_BOX.get()).build(null)
            })

        @JvmField
        val PERFORMANCE_STAND_BLOCK_ENTITY: DeferredHolder<BlockEntityType<*>, BlockEntityType<PerformanceStandBlockEntity>> =
            BLOCK_ENTITY_TYPES.register("performance_stand", Supplier {
                BlockEntityType.Builder.of(::PerformanceStandBlockEntity, PERFORMANCE_STAND_NOTE_BLOCK.get()).build(null)
            })

        private val ENTITY_TYPES: DeferredRegister<EntityType<*>> =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID)

        @JvmField
        val POND_FISHERMAN_RIBBIT: DeferredHolder<EntityType<*>, EntityType<RibbitEntity>> =
            ENTITY_TYPES.register("pond_fisherman_ribbit", Supplier {
                EntityType.Builder.of<RibbitEntity>(
                    { type, level -> FishingPondRibbitEntity(type, level) },
                    MobCategory.CREATURE
                ).sized(0.5f, 0.75f).build("pond_fisherman_ribbit")
            })

        @JvmField
        val PERFORMANCE_STAND_RIBBIT: DeferredHolder<EntityType<*>, EntityType<RibbitEntity>> =
            ENTITY_TYPES.register("performance_stand_ribbit", Supplier {
                EntityType.Builder.of<RibbitEntity>(
                    { type, level -> PerformanceStandRibbitEntity(type, level) },
                    MobCategory.CREATURE
                ).sized(0.5f, 0.75f).build("performance_stand_ribbit")
            })

        private val MENU_TYPES: DeferredRegister<MenuType<*>> = DeferredRegister.create(Registries.MENU, MODID)

        @JvmField
        val POND_TRADE_MENU: DeferredHolder<MenuType<*>, MenuType<PondTradeSelectionMenu>> =
            MENU_TYPES.register("pond_trade_selection", Supplier {
                MenuType(
                    IContainerFactory { id, inventory, buffer ->
                        PondTradeSelectionMenu(id, inventory, buffer)
                    },
                    FeatureFlags.DEFAULT_FLAGS
                )
            })

        @JvmField
        val TRADE_BOX_MENU: DeferredHolder<MenuType<*>, MenuType<TradeBoxMenu>> =
            MENU_TYPES.register("trade_box", Supplier {
                MenuType(
                    IContainerFactory { id, inventory, buffer -> TradeBoxMenu(id, inventory, buffer) },
                    FeatureFlags.DEFAULT_FLAGS
                )
            })

        @JvmField
        val PERFORMANCE_STAND_SETTINGS_MENU: DeferredHolder<MenuType<*>, MenuType<PerformanceStandSettingsMenu>> =
            MENU_TYPES.register("performance_stand_settings", Supplier {
                MenuType(
                    IContainerFactory { id, inventory, buffer -> PerformanceStandSettingsMenu(id, inventory, buffer) },
                    FeatureFlags.DEFAULT_FLAGS
                )
            })

        @JvmField
        val CREATIVE_MODE_TABS: DeferredRegister<CreativeModeTab> =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID)

        @JvmField
        val EXAMPLE_TAB: DeferredHolder<CreativeModeTab, CreativeModeTab> =
            CREATIVE_MODE_TABS.register("main_tab", Supplier {
                CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ribbits_utilities"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon { TRADE_BOX.get().asItem().defaultInstance }
                    .displayItems { _, output ->
                        output.accept(TRADE_BOX.get())
                        output.accept(PERFORMANCE_STAND_NOTE_BLOCK.get())
                    }
                    .build()
            })

        private fun getOrAddMaracaMusicGoal(ribbit: RibbitEntity): MaracaTriggeredMusicGoal {
            for (wrappedGoal: WrappedGoal in ribbit.goalSelector.availableGoals) {
                val goal = wrappedGoal.goal
                if (goal is MaracaTriggeredMusicGoal) return goal
            }
            val goal = MaracaTriggeredMusicGoal(ribbit)
            ribbit.goalSelector.addGoal(0, goal)
            return goal
        }
    }
}
