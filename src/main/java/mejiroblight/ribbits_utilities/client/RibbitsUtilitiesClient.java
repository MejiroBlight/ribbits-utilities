package mejiroblight.ribbits_utilities.client;

import mejiroblight.ribbits_utilities.RibbitsUtilities;
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity;
import mejiroblight.ribbits_utilities.fishingpond.PondTradeSelectionScreen;
import mejiroblight.ribbits_utilities.fishingpond.TradeBoxScreen;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandBlockEntity;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandFuelScreen;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity;
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandSettingsScreen;

import com.yungnickyoung.minecraft.ribbits.client.render.RibbitRenderer;
import com.yungnickyoung.minecraft.ribbits.client.sound.RibbitInstrumentSoundInstance;
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = RibbitsUtilities.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = RibbitsUtilities.MODID, value = Dist.CLIENT)
public class RibbitsUtilitiesClient {
    private static final ResourceLocation RIBBIT_AMBIENT_SOUND =
            ResourceLocation.fromNamespaceAndPath("ribbits", "entity.ribbit.ambient");

    public RibbitsUtilitiesClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        RibbitsUtilities.LOGGER.info("HELLO FROM CLIENT SETUP");
        RibbitsUtilities.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }

    @SubscribeEvent
    static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RibbitsUtilities.POND_FISHERMAN_RIBBIT.get(), RibbitRenderer::new);
        event.registerEntityRenderer(RibbitsUtilities.PERFORMANCE_STAND_RIBBIT.get(), RibbitRenderer::new);
    }

    @SubscribeEvent
    static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(RibbitsUtilities.POND_TRADE_MENU.get(), PondTradeSelectionScreen::new);
        event.register(RibbitsUtilities.TRADE_BOX_MENU.get(), TradeBoxScreen::new);
        event.register(RibbitsUtilities.PERFORMANCE_STAND_FUEL_MENU.get(), PerformanceStandFuelScreen::new);
        event.register(RibbitsUtilities.PERFORMANCE_STAND_SETTINGS_MENU.get(), PerformanceStandSettingsScreen::new);
    }

    @SubscribeEvent
    static void scalePerformanceStandMusic(PlaySoundEvent event) {
        SoundInstance ambientSound = event.getSound();
        if (RIBBIT_AMBIENT_SOUND.equals(ambientSound.getLocation())) {
            PerformanceStandRibbitEntity nearbyStand = findNearbyPerformanceStand(
                    ambientSound.getX(), ambientSound.getY(), ambientSound.getZ());
            if (nearbyStand != null) {
                event.setSound(new ScaledAmbientSound(ambientSound, nearbyStand.ambientVolume()));
            }
            return;
        }

        if (!(event.getSound() instanceof RibbitInstrumentSoundInstance sound)) {
            return;
        }
        RibbitEntity ribbit = sound.getRibbit();
        PerformanceStandRibbitEntity nearbyStand = ribbit instanceof PerformanceStandRibbitEntity
                || ribbit instanceof FishingPondRibbitEntity pond && pond.isPerformanceStandMember()
                ? null
                : findNearbyPerformanceStand(ribbit);
        if (!(ribbit instanceof PerformanceStandRibbitEntity)
                && !(ribbit instanceof FishingPondRibbitEntity pond && pond.isPerformanceStandMember())
                && nearbyStand == null) {
            return;
        }
        event.setSound(new ScaledRibbitSound(sound, nearbyStand));
    }

    private static PerformanceStandRibbitEntity findNearbyPerformanceStand(RibbitEntity ribbit) {
        if (Minecraft.getInstance().level == null) {
            return null;
        }
        return Minecraft.getInstance().level.getEntitiesOfClass(
                        PerformanceStandRibbitEntity.class,
                        ribbit.getBoundingBox().inflate(PerformanceStandBlockEntity.MONITOR_RANGE),
                        stand -> stand.distanceToSqr(ribbit)
                                <= (double) PerformanceStandBlockEntity.MONITOR_RANGE
                                        * PerformanceStandBlockEntity.MONITOR_RANGE)
                .stream()
                .min(java.util.Comparator.comparingDouble(ribbit::distanceToSqr))
                .orElse(null);
    }

    private static PerformanceStandRibbitEntity findNearbyPerformanceStand(double x, double y, double z) {
        if (Minecraft.getInstance().level == null) {
            return null;
        }
        return Minecraft.getInstance().level.getEntitiesOfClass(
                        PerformanceStandRibbitEntity.class,
                        new net.minecraft.world.phys.AABB(x, y, z, x, y, z)
                                .inflate(PerformanceStandBlockEntity.MONITOR_RANGE),
                        stand -> stand.distanceToSqr(x, y, z)
                                <= (double) PerformanceStandBlockEntity.MONITOR_RANGE
                                        * PerformanceStandBlockEntity.MONITOR_RANGE)
                .stream()
                .min(java.util.Comparator.comparingDouble(stand -> stand.distanceToSqr(x, y, z)))
                .orElse(null);
    }

    private static final class ScaledAmbientSound implements SoundInstance {
        private final SoundInstance original;
        private final float volumeMultiplier;

        private ScaledAmbientSound(SoundInstance original, float volumeMultiplier) {
            this.original = original;
            this.volumeMultiplier = volumeMultiplier;
        }

        @Override
        public ResourceLocation getLocation() {
            return original.getLocation();
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            return original.resolve(manager);
        }

        @Override
        public net.minecraft.client.resources.sounds.Sound getSound() {
            return original.getSound();
        }

        @Override
        public net.minecraft.sounds.SoundSource getSource() {
            return original.getSource();
        }

        @Override
        public boolean isLooping() {
            return original.isLooping();
        }

        @Override
        public boolean isRelative() {
            return original.isRelative();
        }

        @Override
        public int getDelay() {
            return original.getDelay();
        }

        @Override
        public float getVolume() {
            return original.getVolume() * volumeMultiplier;
        }

        @Override
        public float getPitch() {
            return original.getPitch();
        }

        @Override
        public double getX() {
            return original.getX();
        }

        @Override
        public double getY() {
            return original.getY();
        }

        @Override
        public double getZ() {
            return original.getZ();
        }

        @Override
        public SoundInstance.Attenuation getAttenuation() {
            return original.getAttenuation();
        }
    }

    private static final class ScaledRibbitSound extends RibbitInstrumentSoundInstance {
        private final RibbitEntity ribbit;
        private final PerformanceStandRibbitEntity nearbyStand;

        private ScaledRibbitSound(
                RibbitInstrumentSoundInstance original, PerformanceStandRibbitEntity nearbyStand) {
            super(original.getRibbit(), original.getTicksOffset(),
                    SoundEvent.createVariableRangeEvent(original.getLocation()));
            this.ribbit = original.getRibbit();
            this.nearbyStand = nearbyStand;
            setSourceId(original.getSourceId());
        }

        @Override
        public float getVolume() {
            float multiplier = 1.0F;
            if (ribbit instanceof PerformanceStandRibbitEntity performer) {
                multiplier = performer.musicVolume();
            } else if (ribbit instanceof FishingPondRibbitEntity pondRibbit
                    && pondRibbit.isPerformanceStandMember()) {
                multiplier = pondRibbit.musicVolume();
            } else if (nearbyStand != null && nearbyStand.isAlive()) {
                multiplier = nearbyStand.musicVolume();
            }
            return super.getVolume() * multiplier;
        }
    }
}
