package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.mejiro_core.ui.AlignItems
import mejiroblight.mejiro_core.ui.ClickEvent
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.DivNode
import mejiroblight.mejiro_core.ui.FlexDirection
import mejiroblight.mejiro_core.ui.JustifyContent
import mejiroblight.mejiro_core.ui.Overflow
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

class PondTradeSelectionScreen(
    menu: PondTradeSelectionMenu,
    inventory: Inventory,
    title: Component
) : UiContainerScreen<PondTradeSelectionMenu>(menu, inventory, title) {
    private val cards = ArrayList<DivNode>()
    private val cardColor = "#FF171411"
    private val selectedColor = "#FFD5A64E"
    private var displayedSelectedIndex = -1
    private var committedSelectedIndex = -1

    init {
        imageWidth = 328
        imageHeight = 224
        inventoryLabelY = imageHeight
    }

    override fun createUi(): UiNode<*> {
        cards.clear()
        displayedSelectedIndex = menu.selectedIndex()
        committedSelectedIndex = menu.committedSelectedIndex()

        return UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.COLUMN)
                    .width(imageWidth)
                    .padding(2, 2, 2, 2)
                    .backgroundColor("#FF171411")
                    .gap(2)
            },
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .padding(2, 0, 2, 4)
                        .backgroundColor("#FF28231E")
                },
                CoreScreenUI.label(title)
            ),
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.COLUMN)
                        .flexGrow(1f)
                        .padding(5, 10, 5, 10)
                        .gap(2)
                        .overflowY(Overflow.SCROLLABLE)
                },
                UiComponents.each(
                    menu.trades(),
                    { style ->
                        style.display(Display.FLEX)
                            .flexDirection(FlexDirection.COLUMN)
                            .gap(2)
                            .overflowY(Overflow.SCROLLABLE)
                    },
                    { trade, index ->
                        UiComponents.state(
                            { displayedSelectedIndex },
                            { style ->
                                style.display(Display.FLEX)
                                    .flexDirection(FlexDirection.COLUMN)
                                    .backgroundColor("#FF383027")
                                    .padding(4, 4, 8, 4)
                                    .gap(2)
                                    .minHeight(28)
                                    .border(if (index == displayedSelectedIndex) "#FF766042" else "#FF1B1815", 2)
                            },
                            CoreScreenUI.label(
                                Component.translatable(
                                    "gui.ribbits_utilities.trade_number",
                                    index + 1
                                )
                            ),
                            UiComponents.div(
                                { style ->
                                    style.display(Display.FLEX)
                                        .flexDirection(FlexDirection.ROW)
                                        .alignItems(AlignItems.CENTER)
                                        .gap(4)
                                },
                                UiComponents.each(
                                    trade.requirements(),
                                    { style ->
                                        style.display(Display.FLEX)
                                            .flexDirection(FlexDirection.ROW)
                                            .alignItems(AlignItems.CENTER)
                                            .gap(4)
                                    },
                                    { ingredient, _ ->
                                        CoreScreenUI.itemSlot(
                                            ingredient.item().copyWithCount(ingredient.count())
                                        )
                                    }
                                ),
                                UiComponents.div({ style -> style.flexGrow(1f) }),
                                CoreScreenUI.label(Component.literal("->"))
                                    .style(UiStyle.builder().width(28).build()),
                                CoreScreenUI.itemSlot(trade.result())
                            )
                        ).onClick { event: ClickEvent ->
                            if (event.button() != 0) return@onClick
                            displayedSelectedIndex =
                                if (displayedSelectedIndex == index) -1 else index
                            clickMenuButton(PondTradeSelectionMenu.TRADE_BUTTON_OFFSET + index)
                            event.stopPropagation()
                        }
                    }
                ),
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .flexShrink(1f)
                            .flexDirection(FlexDirection.ROW)
                            .gap(8)
                            .padding(8)
                            .alignItems(AlignItems.CENTER)
                            .justifyContent(JustifyContent.CENTER)
                            .children { style ->
                                style.flexGrow(1f)
                                    .backgroundColor("#FF383027")
                                    .padding(8)
                            }
                    },
                    UiComponents.button(
                        Component.translatable("gui.ribbits_utilities.pond_trade_selection.apply"),
                    ) {
                        clickMenuButton(
                            PondTradeSelectionMenu.applySelectionButtonId(displayedSelectedIndex)
                        )
                        committedSelectedIndex = displayedSelectedIndex
                        onClose()
                    },
                    UiComponents.button(
                        Component.translatable("gui.ribbits_utilities.pond_trade_selection.cancel"),
                    ) {
                        clickMenuButton(PondTradeSelectionMenu.CANCEL_BUTTON_ID)
                        displayedSelectedIndex = committedSelectedIndex
                        onClose()
                    }
                )
            )
        )
    }

    // private fun updateCardSelection() {
    //     cards.forEachIndexed { index, card ->
    //         card.style(
    //             UiStyle.builder()
    //                 .display(Display.FLEX)
    //                 .flexDirection(FlexDirection.COLUMN)
    //                 .margin(0, 12, 0, 0)
    //                 .backgroundColor(if (index == displayedSelectedIndex) selectedColor else cardColor)
    //                 .build()
    //         )
    //     }
    // }

    private fun clickMenuButton(buttonId: Int) {
        val client = minecraft ?: return
        val gameMode = client.gameMode ?: return
        client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
        gameMode.handleInventoryButtonClick(menu.containerId, buttonId)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

}
