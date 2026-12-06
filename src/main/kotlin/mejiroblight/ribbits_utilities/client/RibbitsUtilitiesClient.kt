package mejiroblight.ribbits_utilities.client

import mejiroblight.ribbits_utilities.RibbitsUtilities
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity
import mejiroblight.ribbits_utilities.fishingpond.PondTradeSelectionScreen
import mejiroblight.ribbits_utilities.fishingpond.TradeBoxScreen
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandBlockEntity
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandSettingsScreen
import com.yungnickyoung.minecraft.ribbits.client.render.RibbitRenderer
import com.yungnickyoung.minecraft.ribbits.client.sound.RibbitInstrumentSoundInstance
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.client.sounds.SoundManager
import net.minecraft.client.sounds.WeighedSoundEvents
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvent
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.fml.common.Mod
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.gui.ConfigurationScreen
import net.neoforged.neoforge.client.gui.IConfigScreenFactory
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent
import net.minecraft.world.phys.AABB
import java.util.Comparator

@Mod(value = RibbitsUtilities.MODID, dist = [Dist.CLIENT])
@EventBusSubscriber(modid = RibbitsUtilities.MODID, value = [Dist.CLIENT])
class RibbitsUtilitiesClient(container: ModContainer) {
    init {
        container.registerExtensionPoint(
            IConfigScreenFactory::class.java,
            IConfigScreenFactory { _, parent -> ConfigurationScreen(container, parent) }
        )
    }

    private class ScaledAmbientSound(
        private val original: SoundInstance,
        private val volumeMultiplier: Float
    ) : SoundInstance {
        override fun getLocation(): ResourceLocation = original.location
        override fun resolve(manager: SoundManager): WeighedSoundEvents? = original.resolve(manager)
        override fun getSound(): net.minecraft.client.resources.sounds.Sound = original.sound
        override fun getSource(): net.minecraft.sounds.SoundSource = original.source
        override fun isLooping(): Boolean = original.isLooping
        override fun isRelative(): Boolean = original.isRelative
        override fun getDelay(): Int = original.delay
        override fun getVolume(): Float = original.volume * volumeMultiplier
        override fun getPitch(): Float = original.pitch
        override fun getX(): Double = original.x
        override fun getY(): Double = original.y
        override fun getZ(): Double = original.z
        override fun getAttenuation(): SoundInstance.Attenuation = original.attenuation
    }

    private class ScaledRibbitSound(
        original: RibbitInstrumentSoundInstance,
        private val nearbyStand: PerformanceStandRibbitEntity?
    ) : RibbitInstrumentSoundInstance(
        original.ribbit,
        original.ticksOffset,
        SoundEvent.createVariableRangeEvent(original.location)
    ) {
        private val ribbit: RibbitEntity = original.ribbit

        init {
            setSourceId(original.sourceId)
        }

        override fun getVolume(): Float {
            val multiplier = when (val entity = ribbit) {
                is PerformanceStandRibbitEntity -> entity.musicVolume()
                is FishingPondRibbitEntity -> if (entity.isPerformanceStandMember()) entity.musicVolume()
                    else nearbyStand?.takeIf { it.isAlive }?.musicVolume() ?: 1.0f
                else -> nearbyStand?.takeIf { it.isAlive }?.musicVolume() ?: 1.0f
            }
            return super.getVolume() * multiplier
        }
    }

    companion object {
        private val RIBBIT_AMBIENT_SOUND =
            ResourceLocation.fromNamespaceAndPath("ribbits", "entity.ribbit.ambient")

        @JvmStatic
        @SubscribeEvent
        fun onClientSetup(event: FMLClientSetupEvent) {
            RibbitsUtilities.LOGGER.info("HELLO FROM CLIENT SETUP")
            RibbitsUtilities.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().user.name)
        }

        @JvmStatic
        @SubscribeEvent
        fun registerEntityRenderers(event: EntityRenderersEvent.RegisterRenderers) {
            event.registerEntityRenderer(RibbitsUtilities.POND_FISHERMAN_RIBBIT.get(), ::RibbitRenderer)
            event.registerEntityRenderer(RibbitsUtilities.PERFORMANCE_STAND_RIBBIT.get(), ::RibbitRenderer)
        }

        @JvmStatic
        @SubscribeEvent
        fun registerMenuScreens(event: RegisterMenuScreensEvent) {
            event.register(RibbitsUtilities.POND_TRADE_MENU.get(), ::PondTradeSelectionScreen)
            event.register(RibbitsUtilities.TRADE_BOX_MENU.get(), ::TradeBoxScreen)
            event.register(RibbitsUtilities.PERFORMANCE_STAND_SETTINGS_MENU.get(), ::PerformanceStandSettingsScreen)
        }

        @JvmStatic
        @SubscribeEvent
        fun scalePerformanceStandMusic(event: PlaySoundEvent) {
            val ambientSound = event.sound ?: return
            if (RIBBIT_AMBIENT_SOUND == ambientSound.location) {
                val stand = findNearbyPerformanceStand(ambientSound.x, ambientSound.y, ambientSound.z)
                if (stand != null) event.sound = ScaledAmbientSound(ambientSound, stand.ambientVolume())
                return
            }
            val sound = ambientSound as? RibbitInstrumentSoundInstance ?: return
            val ribbit = sound.ribbit
            val belongsToStand = ribbit is PerformanceStandRibbitEntity ||
                ribbit is FishingPondRibbitEntity && ribbit.isPerformanceStandMember()
            val nearbyStand = if (belongsToStand) null else findNearbyPerformanceStand(ribbit)
            if (!belongsToStand && nearbyStand == null) return
            event.sound = ScaledRibbitSound(sound, nearbyStand)
        }

        private fun findNearbyPerformanceStand(ribbit: RibbitEntity): PerformanceStandRibbitEntity? {
            val level = Minecraft.getInstance().level ?: return null
            return level.getEntitiesOfClass(
                PerformanceStandRibbitEntity::class.java,
                ribbit.boundingBox.inflate(PerformanceStandBlockEntity.PERFORMANCE_RANGE.toDouble())
            ) { stand ->
                stand.distanceToSqr(ribbit) <=
                    PerformanceStandBlockEntity.PERFORMANCE_RANGE.toDouble() * PerformanceStandBlockEntity.PERFORMANCE_RANGE
            }.minWithOrNull(Comparator.comparingDouble { ribbit.distanceToSqr(it) })
        }

        private fun findNearbyPerformanceStand(x: Double, y: Double, z: Double): PerformanceStandRibbitEntity? {
            val level = Minecraft.getInstance().level ?: return null
            val range = PerformanceStandBlockEntity.PERFORMANCE_RANGE.toDouble()
            return level.getEntitiesOfClass(
                PerformanceStandRibbitEntity::class.java,
                AABB(x, y, z, x, y, z).inflate(range)
            ) { stand -> stand.distanceToSqr(x, y, z) <= range * range }
                .minWithOrNull(Comparator.comparingDouble { it.distanceToSqr(x, y, z) })
        }
    }
}
