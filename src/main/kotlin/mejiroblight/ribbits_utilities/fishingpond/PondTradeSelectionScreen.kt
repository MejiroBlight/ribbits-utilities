package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.mejiro_core.ui.ClickEvent
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.DivNode
import mejiroblight.mejiro_core.ui.FlexDirection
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
import net.minecraft.world.item.ItemStack

class PondTradeSelectionScreen(
    menu: PondTradeSelectionMenu,
    inventory: Inventory,
    title: Component
) : UiContainerScreen<PondTradeSelectionMenu>(menu, inventory, title) {
    private var tradeList: DivNode? = null
    private val cards = ArrayList<DivNode>()
    private var displayedSelectedIndex = -1
    private var committedSelectedIndex = -1

    init {
        imageWidth = 328
        imageHeight = 224
        inventoryLabelY = imageHeight
    }

    override fun createUi(): UiNode<*> {
        cards.clear()
        tradeList = null
        displayedSelectedIndex = menu.selectedIndex()
        committedSelectedIndex = menu.committedSelectedIndex()

        val root = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(imageWidth).height(imageHeight).padding(1, 2, 8, 2)
                .backgroundColor("#FF171411").gap(5).build()
        )
        val panel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(0).flexGrow(1f).padding(1, 0, 2, 0).backgroundColor("#FF40362D").build()
        )
        root.add(panel)
        panel.add(
            UiComponents.div(CoreScreenUI.label(title)).style(
                UiStyle.builder().display(Display.FLEX).height(25).padding(0, 10, 0, 10)
                    .backgroundColor("#FF28231E").build()
            )
        )

        val list = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(0).flexGrow(1f).padding(0, 10, 0, 10).gap(CARD_GAP)
                .overflowY(Overflow.SCROLLABLE).build()
        )
        tradeList = list
        panel.add(list)
        if (menu.tradeCount() == 0) {
            list.add(
                CoreScreenUI.label(Component.translatable("gui.ribbits_utilities.no_trades"))
                    .style(UiStyle.builder().margin(10, 0, 0, 12).build())
            )
        } else {
            for (index in 0 until menu.tradeCount()) cards.add(createTradeCard(index))
            updateCardSelection()
        }

        val footer = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW)
                .height(ACTION_BUTTON_HEIGHT).gap(8).margin(13, 0, 0, 0).build()
        )
        footer.add(UiComponents.div().style(UiStyle.builder().flexGrow(1f).build()))
        footer.add(
            CoreScreenUI.button(
                Component.translatable("gui.ribbits_utilities.pond_trade_selection.apply"),
                ACTION_BUTTON_WIDTH,
                ACTION_BUTTON_HEIGHT
            ) {
                clickMenuButton(PondTradeSelectionMenu.applySelectionButtonId(displayedSelectedIndex))
                committedSelectedIndex = displayedSelectedIndex
                onClose()
            }
        )
        footer.add(
            CoreScreenUI.button(
                Component.translatable("gui.ribbits_utilities.pond_trade_selection.cancel"),
                ACTION_BUTTON_WIDTH,
                ACTION_BUTTON_HEIGHT
            ) {
                clickMenuButton(PondTradeSelectionMenu.CANCEL_BUTTON_ID)
                displayedSelectedIndex = committedSelectedIndex
                updateCardSelection()
                onClose()
            }
        )
        footer.add(UiComponents.div().style(UiStyle.builder().flexGrow(1f).build()))
        panel.add(footer)
        return root
    }

    private fun createTradeCard(index: Int): DivNode {
        val card = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(CARD_HEIGHT).margin(0, 12, 0, 0).backgroundColor("#FF171411").build()
        ).onClick { event: ClickEvent ->
            if (event.button() != 0) return@onClick
            displayedSelectedIndex = if (displayedSelectedIndex == index) -1 else index
            clickMenuButton(PondTradeSelectionMenu.TRADE_BUTTON_OFFSET + index)
            updateCardSelection()
            event.stopPropagation()
        }
        tradeList!!.add(card)
        val content = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(CARD_HEIGHT - 10).margin(1).padding(3, 6, 5, 6).gap(7)
                .backgroundColor("#FF383027").build()
        )
        card.add(content)
        content.add(
            UiComponents.div(
                CoreScreenUI.label(Component.translatable("gui.ribbits_utilities.trade_number", index + 1))
                    .style(
                        UiStyle.builder().margin(0, 0, 0, 1).textColor(CoreScreenUI.TEXT_COLOR)
                            .fontSize(9).textShadow(true).build()
                    )
            ).style(UiStyle.builder().display(Display.FLEX).height(12).build())
        )

        val trade = menu.trade(index)
        val products = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW).height(18).gap(4).build()
        )
        val ingredients = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW).height(18).build()
        )
        trade.requirements().forEach { requirement ->
            ingredients.add(itemSlot(requirement.item().copyWithCount(requirement.count())))
        }
        products.add(ingredients)
        products.add(UiComponents.div().style(UiStyle.builder().flexGrow(1f).build()))
        products.add(CoreScreenUI.label(Component.literal("->")).style(UiStyle.builder().width(28).height(18).build()))
        products.add(itemSlot(trade.result(), 14))
        content.add(products)
        return card
    }

    private fun updateCardSelection() {
        cards.forEachIndexed { index, card ->
            card.style(
                UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                    .height(CARD_HEIGHT).margin(0, 12, 0, 0)
                    .backgroundColor(if (index == displayedSelectedIndex) "#FFD5A64E" else "#FF171411")
                    .build()
            )
        }
    }

    private fun itemSlot(stack: ItemStack, marginRight: Int = 0): DivNode {
        val slot = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(18).height(18).margin(0, marginRight, 0, 0)
                .padding(1).backgroundColor("#FF51473D").border("#FF1B1815", 1).build()
        )
        slot.add(CoreScreenUI.item(stack))
        return slot
    }

    private fun clickMenuButton(buttonId: Int) {
        val client = minecraft ?: return
        val gameMode = client.gameMode ?: return
        client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
        gameMode.handleInventoryButtonClick(menu.containerId, buttonId)
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    companion object {
        private const val CARD_HEIGHT = 48
        private const val CARD_GAP = 5
        private const val ACTION_BUTTON_WIDTH = 96
        private const val ACTION_BUTTON_HEIGHT = 22
    }
}
