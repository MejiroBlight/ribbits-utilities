package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.mejiro_core.ui.ButtonNode
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.DivNode
import mejiroblight.mejiro_core.ui.FlexDirection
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

class PerformanceStandSettingsScreen(
    menu: PerformanceStandSettingsMenu,
    inventory: Inventory,
    title: Component
) : UiContainerScreen<PerformanceStandSettingsMenu>(menu, inventory, title) {
    init {
        imageWidth = 228
        imageHeight = 168
        inventoryLabelY = imageHeight + 20
    }

    override fun createUi(): UiNode<*> {
        val root = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(imageWidth).height(imageHeight).padding(2).backgroundColor("#FF171411").build()
        )
        val panel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(0).flexGrow(1f).padding(1).backgroundColor("#FF40362D").build()
        )
        root.add(panel)
        panel.add(
            UiComponents.div(CoreScreenUI.label(title)).style(
                UiStyle.builder().display(Display.FLEX).height(14).padding(0, 6, 0, 6)
                    .backgroundColor("#FF28231E").build()
            )
        )
        val settings = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(0).flexGrow(1f).padding(10, 6, 19, 6).gap(7).build()
        )
        panel.add(settings)
        settings.add(
            settingRow(
                Supplier { Component.translatable("gui.ribbits_utilities.performance_stand.volume", menu.value(0)) },
                actionButton(0, "-", 20), actionButton(1, "+", 20)
            )
        )
        settings.add(
            settingRow(
                Supplier { Component.translatable("gui.ribbits_utilities.performance_stand.loops", menu.value(1)) },
                actionButton(2, "-", 20), actionButton(3, "+", 20)
            )
        )
        settings.add(
            settingRow(
                Supplier { Component.translatable("gui.ribbits_utilities.performance_stand.schedule") },
                CoreScreenUI.button(Supplier { scheduleButtonText() }, 56, 18) { clickMenuButton(4) }
            )
        )
        settings.add(
            settingRow(
                Supplier { timeLabel() },
                actionButton(5, "-6m", 28), actionButton(6, "+6m", 28)
            )
        )
        settings.add(
            settingRow(
                Supplier {
                    Component.translatable(
                        "gui.ribbits_utilities.performance_stand.ambient_volume", menu.value(4)
                    )
                },
                actionButton(7, "-", 20), actionButton(8, "+", 20)
            )
        )
        return root
    }

    private fun settingRow(label: Supplier<Component>, vararg buttons: ButtonNode): DivNode {
        val row = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW).height(18).gap(4).build()
        )
        row.add(
            CoreScreenUI.label(label).style(
                UiStyle.builder().flexGrow(1f).textColor(CoreScreenUI.TEXT_COLOR)
                    .fontSize(9).textShadow(true).build()
            )
        )
        buttons.forEach(row::add)
        return row
    }

    private fun actionButton(action: Int, label: String, width: Int): ButtonNode =
        CoreScreenUI.button(Component.literal(label), width, 18) { clickMenuButton(action) }

    private fun timeLabel(): Component {
        val hour = (menu.value(3) / 1000 + 6) % 24
        val minute = menu.value(3) % 1000 * 60 / 1000
        return Component.translatable("gui.ribbits_utilities.performance_stand.time", hour, minute)
    }

    private fun scheduleButtonText(): Component =
        Component.translatable(
            if (menu.value(2) == 1) "gui.ribbits_utilities.performance_stand.schedule_on"
            else "gui.ribbits_utilities.performance_stand.schedule_off"
        )

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    private fun clickMenuButton(buttonId: Int) {
        val client = minecraft ?: return
        val gameMode = client.gameMode ?: return
        client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
        gameMode.handleInventoryButtonClick(menu.containerId, buttonId)
    }
}
