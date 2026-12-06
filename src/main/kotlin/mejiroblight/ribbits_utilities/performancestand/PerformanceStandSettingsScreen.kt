package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.mejiro_core.ui.AlignItems
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.FlexDirection
import mejiroblight.mejiro_core.ui.JustifyContent
import mejiroblight.mejiro_core.ui.UiComponents
import mejiroblight.mejiro_core.ui.UiContainerScreen
import mejiroblight.mejiro_core.ui.UiNode
import mejiroblight.mejiro_core.ui.UiStyle
import mejiroblight.ribbits_utilities.client.CoreScreenUI
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.player.Inventory
import java.util.function.Supplier
import kotlin.math.roundToInt

class PerformanceStandSettingsScreen(
    menu: PerformanceStandSettingsMenu,
    inventory: Inventory,
    title: Component
) : UiContainerScreen<PerformanceStandSettingsMenu>(menu, inventory, title) {
    init {
        imageWidth = 228
        imageHeight = 196
        inventoryLabelY = imageHeight + 20
    }

    override fun createUi(): UiNode<*> {
        var volumeValue = 0.0
        var loopsValue = 1
        var scheduleEnabledValue = false
        var scheduledTimeValue = 6000
        var ambientVolumeValue = 0.0
        var settingsReady = false
        fun synchronizeSettings() {
            if (!settingsReady && menu.isSettingsSynchronized()) {
                volumeValue = menu.value(0).toDouble()
                loopsValue = menu.value(1)
                scheduleEnabledValue = menu.value(2) == 1
                scheduledTimeValue = menu.value(3)
                ambientVolumeValue = menu.value(4).toDouble()
                settingsReady = true
            }
        }
        val updateVolume: (Double) -> Unit = { value ->
            synchronizeSettings()
            if (settingsReady) {
                volumeValue = (value / 10.0).roundToInt().coerceIn(0, 10) * 10.0
            }
        }
        val updateAmbientVolume: (Double) -> Unit = { value ->
            synchronizeSettings()
            if (settingsReady) {
                ambientVolumeValue = (value / 10.0).roundToInt().coerceIn(0, 10) * 10.0
            }
        }
        fun applySettings() {
            synchronizeSettings()
            if (!settingsReady) return

            val currentVolume = menu.value(0)
            val targetVolume = volumeValue.roundToInt()
            val volumeAction = if (targetVolume >= currentVolume) 1 else 0
            repeat(kotlin.math.abs(targetVolume - currentVolume) / 10) {
                sendMenuButton(volumeAction)
            }

            val currentLoops = menu.value(1)
            val loopAction = if (loopsValue >= currentLoops) 3 else 2
            repeat(kotlin.math.abs(loopsValue - currentLoops)) {
                sendMenuButton(loopAction)
            }

            if (scheduleEnabledValue != (menu.value(2) == 1)) sendMenuButton(4)

            val currentTime = menu.value(3)
            val forwardSteps = Math.floorMod(scheduledTimeValue - currentTime, 24_000) / 100
            val backwardSteps = Math.floorMod(currentTime - scheduledTimeValue, 24_000) / 100
            val timeAction = if (forwardSteps <= backwardSteps) 6 else 5
            repeat(minOf(forwardSteps, backwardSteps)) {
                sendMenuButton(timeAction)
            }

            val currentAmbientVolume = menu.value(4)
            val targetAmbientVolume = ambientVolumeValue.roundToInt()
            val ambientAction = if (targetAmbientVolume >= currentAmbientVolume) 8 else 7
            repeat(kotlin.math.abs(targetAmbientVolume - currentAmbientVolume) / 10) {
                sendMenuButton(ambientAction)
            }
            onClose()
        }

        return UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.COLUMN)
                    .width(imageWidth)
                    .height(imageHeight)
                    .padding(2)
                    .backgroundColor("#FF171411")
            },
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.COLUMN)
                        .flexGrow(1f)
                        .padding(1)
                        .backgroundColor("#FF40362D")
                },
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .height(18)
                            .padding(0, 8, 0, 8)
                            .backgroundColor("#FF28231E")
                    },
                    CoreScreenUI.label(title)
                ),
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .flexDirection(FlexDirection.COLUMN)
                            .flexGrow(1f)
                            .padding(8)
                            .gap(6)
                    },
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .alignItems(AlignItems.CENTER)
                                .gap(4)
                        },
                        CoreScreenUI.label(
                            Supplier {
                                synchronizeSettings()
                                Component.translatable(
                                    "gui.ribbits_utilities.performance_stand.volume",
                                    volumeValue.roundToInt()
                                )
                            }
                        ).style(
                            UiStyle.builder()
                                .flexGrow(1f)
                                .textColor(CoreScreenUI.TEXT_COLOR)
                                .fontSize(9)
                                .textShadow(true)
                                .build()
                        ),
                        UiComponents.slider(
                            0.0,
                            100.0,
                            {
                                synchronizeSettings()
                                volumeValue
                            },
                            updateVolume
                        )
                            .style(UiStyle.builder().width(116).build())
                            .trackStyle { style ->
                                style.height(4).backgroundColor("#FF292929")
                            }
                            .thumbStyle { style ->
                                style.width(8)
                                    .height(14)
                                    .rounded(3)
                                    .backgroundColor("#FFE7D8BF")
                                    .hoverBackgroundColor("#FFFFFFFF")
                            }
                    ),
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .alignItems(AlignItems.CENTER)
                                .gap(4)
                        },
                        CoreScreenUI.label(
                            Supplier {
                                synchronizeSettings()
                                Component.translatable(
                                    "gui.ribbits_utilities.performance_stand.loops",
                                    loopsValue
                                )
                            }
                        ).style(
                            UiStyle.builder()
                                .flexGrow(1f)
                                .textColor(CoreScreenUI.TEXT_COLOR)
                                .fontSize(9)
                                .textShadow(true)
                                .build()
                        ),
                        CoreScreenUI.button(Component.literal("-"), 20) {
                            synchronizeSettings()
                            if (settingsReady) loopsValue = (loopsValue - 1).coerceAtLeast(1)
                        },
                        CoreScreenUI.button(Component.literal("+"), 20) {
                            synchronizeSettings()
                            if (settingsReady) loopsValue = (loopsValue + 1).coerceAtMost(10)
                        }
                    ),
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .alignItems(AlignItems.CENTER)
                                .gap(4)
                        },
                        CoreScreenUI.label(
                            Supplier {
                                synchronizeSettings()
                                Component.translatable(
                                    "gui.ribbits_utilities.performance_stand.ambient_volume",
                                    ambientVolumeValue.roundToInt()
                                )
                            }
                        ).style(
                            UiStyle.builder()
                                .flexGrow(1f)
                                .textColor(CoreScreenUI.TEXT_COLOR)
                                .fontSize(9)
                                .textShadow(true)
                                .build()
                        ),
                        UiComponents.slider(
                            0.0,
                            100.0,
                            {
                                synchronizeSettings()
                                ambientVolumeValue
                            },
                            updateAmbientVolume
                        )
                            .style(UiStyle.builder().width(116).build())
                            .trackStyle { style ->
                                style.height(4).backgroundColor("#FF292929")
                            }
                            .thumbStyle { style ->
                                style.width(8)
                                    .height(14)
                                    .rounded(3)
                                    .backgroundColor("#FFE7D8BF")
                                    .hoverBackgroundColor("#FFFFFFFF")
                            }
                    ),
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .alignItems(AlignItems.CENTER)
                                .gap(4)
                        },
                        CoreScreenUI.label(
                            Component.translatable(
                                "gui.ribbits_utilities.performance_stand.schedule"
                            )
                        ).style(
                            UiStyle.builder()
                                .flexGrow(1f)
                                .textColor(CoreScreenUI.TEXT_COLOR)
                                .fontSize(9)
                                .textShadow(true)
                                .build()
                        ),
                        CoreScreenUI.button(
                            Supplier {
                                synchronizeSettings()
                                Component.translatable(
                                    if (scheduleEnabledValue) {
                                        "gui.ribbits_utilities.performance_stand.schedule_on"
                                    } else {
                                        "gui.ribbits_utilities.performance_stand.schedule_off"
                                    }
                                )
                            }
                        ) {
                            synchronizeSettings()
                            if (settingsReady) scheduleEnabledValue = !scheduleEnabledValue
                        }
                    ),
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .alignItems(AlignItems.CENTER)
                                .gap(4)
                        },
                        CoreScreenUI.label(
                            Supplier {
                                synchronizeSettings()
                                val time = scheduledTimeValue
                                val hour = (time / 1000 + 6) % 24
                                val minute = time % 1000 * 60 / 1000
                                Component.translatable(
                                    "gui.ribbits_utilities.performance_stand.time",
                                    hour,
                                    minute
                                )
                            }
                        ).style(
                            UiStyle.builder()
                                .flexGrow(1f)
                                .textColor(CoreScreenUI.TEXT_COLOR)
                                .fontSize(9)
                                .textShadow(true)
                                .build()
                        ),
                        CoreScreenUI.button(Component.literal("-6m")) {
                            synchronizeSettings()
                            if (settingsReady) {
                                scheduledTimeValue = Math.floorMod(scheduledTimeValue - 100, 24_000)
                            }
                        },
                        CoreScreenUI.button(Component.literal("+6m")) {
                            synchronizeSettings()
                            if (settingsReady) {
                                scheduledTimeValue = Math.floorMod(scheduledTimeValue + 100, 24_000)
                            }
                        }
                    ),
                    UiComponents.div(
                        { style ->
                            style.display(Display.FLEX)
                                .flexDirection(FlexDirection.ROW)
                                .justifyContent(JustifyContent.CENTER)
                                .gap(8)
                                .padding(4)
                                .children { childStyle ->
                                    childStyle.flexGrow(1f)
                                        .backgroundColor("#FF383027")
                                        .padding(8)
                                }
                        },
                        CoreScreenUI.button(
                            Component.translatable("gui.ribbits_utilities.pond_trade_selection.apply")
                        ) {
                            applySettings()
                        },
                        CoreScreenUI.button(
                            Component.translatable("gui.ribbits_utilities.pond_trade_selection.cancel")
                        ) {
                            playClickSound()
                            onClose()
                        }
                    )
                )
            )
        )
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    private fun clickMenuButton(buttonId: Int) {
        playClickSound()
        sendMenuButton(buttonId)
    }

    private fun playClickSound() {
        val client = minecraft ?: return
        client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
    }

    private fun sendMenuButton(buttonId: Int) {
        val client = minecraft ?: return
        val gameMode = client.gameMode ?: return
        gameMode.handleInventoryButtonClick(menu.containerId, buttonId)
    }
}
