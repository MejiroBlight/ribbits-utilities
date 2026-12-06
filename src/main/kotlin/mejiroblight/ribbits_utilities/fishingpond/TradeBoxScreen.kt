package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.mejiro_core.ui.ClickEvent
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.DivNode
import mejiroblight.mejiro_core.ui.FlexDirection
import mejiroblight.mejiro_core.ui.ItemNode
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
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.function.Supplier

class TradeBoxScreen(
    menu: TradeBoxMenu,
    inventory: Inventory,
    title: Component
) : UiContainerScreen<TradeBoxMenu>(menu, inventory, title) {
    private var progressFill: DivNode? = null
    private var hopperButton: DivNode? = null
    private var displayedProgressWidth = -1
    private val ghostSlots = ArrayList<GhostSlot>()

    init {
        imageWidth = 196
        imageHeight = 190
        inventoryLabelY = 96
    }

    override fun createUi(): UiNode<*> {
        progressFill = null
        hopperButton = null
        displayedProgressWidth = -1
        ghostSlots.clear()

        val root = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW)
                .width(imageWidth).height(imageHeight).build()
        )
        val mainPanel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(imageWidth - TAB_WIDTH - 2).height(imageHeight - 2).padding(1)
                .backgroundColor("#FF171411").build()
        )
        root.add(mainPanel)
        val content = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .height(0).flexGrow(1f).padding(1).backgroundColor("#FF40362D").build()
        )
        mainPanel.add(content)

        val header = if (menu.isJunkTab()) {
            Component.translatable("gui.ribbits_utilities.trade_box.junk_title")
        } else title
        content.add(
            UiComponents.div(
                CoreScreenUI.label(header).style(
                    UiStyle.builder().margin(0, 0, 0, 6).textColor(CoreScreenUI.TEXT_COLOR)
                        .fontSize(9).textShadow(true).build()
                )
            ).style(UiStyle.builder().display(Display.FLEX).height(13).backgroundColor("#FF28231E").build())
        )

        if (menu.isJunkTab()) {
            content.add(createJunkStorage())
            val hopperRow = createHopperButtonRow()
            hopperRow.add(UiComponents.div().style(UiStyle.builder().flexGrow(1f).build()))
            addHopperButton(hopperRow)
            content.add(hopperRow)
            content.add(createInventoryPanel(1))
        } else {
            content.add(createRecipeArea())
            content.add(createInventoryPanel(20))
        }

        val tabs = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(TAB_WIDTH).height(imageHeight - 8).padding(8, 0, 0, 0).build()
        )
        root.add(tabs)
        addTab(tabs, ItemStack(Items.COD), !menu.isJunkTab(), 0)
        addTab(tabs, ItemStack(Items.STICK), menu.isJunkTab(), 1)
        return root
    }

    private fun createRecipeArea(): DivNode {
        val inputPanel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(54).height(58).padding(6, 4, 0, 6).backgroundColor("#FF302923").build()
        )
        for (row in 0 until 2) {
            val slots = UiComponents.div().style(
                UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW).height(18).build()
            )
            for (column in 0 until 3) {
                val slotIndex = row * 3 + column
                createGhostItem(slotIndex) { ghostIngredient(slotIndex) }
                slots.add(CoreScreenUI.itemSlot(ItemStack.EMPTY))
            }
            inputPanel.add(slots)
        }

        val connector = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(28).height(64).build()
        )
        connector.add(
            CoreScreenUI.label(Component.literal("->"))
                .style(UiStyle.builder().width(28).height(14).margin(26, 0, 0, 0).build())
        )
        val progressTrack = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(24).height(6).margin(31, 0, 0, 2)
                .backgroundColor("#FF5A5146").build()
        )
        progressFill = UiComponents.div().style(
            UiStyle.builder().width(0).height(6).backgroundColor("#FF71B84A").build()
        )
        progressTrack.add(progressFill!!)
        connector.add(progressTrack)

        val outputPanel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(18).height(18).margin(19, 0, 0, 1)
                .padding(5).backgroundColor("#FF302923").build()
        )
        outputPanel.add(CoreScreenUI.itemSlot(ItemStack.EMPTY))
        createGhostItem(FishingPondTrade.MAX_INGREDIENTS) {
            menu.selectedTrade()?.result() ?: ItemStack.EMPTY
        }
        return UiComponents.div(inputPanel, connector, outputPanel).style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW)
                .height(64).margin(6, 0, 0, 22).gap(1).build()
        )
    }

    private fun createJunkStorage(): DivNode {
        val storage = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(162).height(54).margin(15, 4, 0, 4).padding(2, 0, 0, 2)
                .backgroundColor("#FF302923").build()
        )
        repeat(3) { storage.add(emptySlotRow(9)) }
        return storage
    }

    private fun createInventoryPanel(marginTop: Int): DivNode {
        val inventoryPanel = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN)
                .width(162).height(76).margin(marginTop, 4, 0, 4).padding(3, 0, 1, 2)
                .backgroundColor("#FF302923").build()
        )
        val playerRows = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.COLUMN).build()
        )
        repeat(3) { playerRows.add(emptySlotRow(9)) }
        inventoryPanel.add(playerRows)
        inventoryPanel.add(UiComponents.div().style(UiStyle.builder().height(4).build()))
        inventoryPanel.add(emptySlotRow(9))
        return inventoryPanel
    }

    private fun emptySlotRow(count: Int): DivNode {
        val row = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW).height(18).build()
        )
        repeat(count) { row.add(CoreScreenUI.itemSlot(ItemStack.EMPTY)) }
        return row
    }

    private fun createHopperButtonRow(): DivNode =
        UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).flexDirection(FlexDirection.ROW)
                .height(HOPPER_BUTTON_SIZE).padding(0, 5, 0, 0).build()
        )

    override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        updateUiBeforeRender()
        super.render(graphics, mouseX, mouseY, partialTick)
        val hoveredItem = getHoveredItem(mouseX, mouseY)
        if (!hoveredItem.isEmpty) graphics.renderTooltip(font, hoveredItem, mouseX, mouseY)
    }

    private fun updateUiBeforeRender() {
        val progressFill = progressFill
        if (progressFill != null) {
            val progressWidth = if (menu.duration() <= 0) 0
            else (menu.progress() * 24 / menu.duration()).coerceIn(0, 24)
            if (progressWidth != displayedProgressWidth) {
                displayedProgressWidth = progressWidth
                progressFill.style(
                    UiStyle.builder().width(progressWidth).height(6).backgroundColor("#FF71B84A").build()
                )
                layoutUi()
            }
        }
        hopperButton?.style(
            UiStyle.builder().width(HOPPER_BUTTON_SIZE).height(HOPPER_BUTTON_SIZE)
                .backgroundColor(if (menu.junkHopperOutputEnabled()) "#FF766042" else "#FF51473D").build()
        )
    }

    private fun addTab(tabs: DivNode, icon: ItemStack, selected: Boolean, menuButton: Int) {
        val tab = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(TAB_WIDTH - 4).height(TAB_HEIGHT - 4)
                .padding(2).backgroundColor(if (selected) "#FF766042" else "#FF51473D").build()
        ).onClick { event: ClickEvent ->
            if (event.button() == 0) {
                playClickSound()
                sendMenuButton(menuButton)
            }
        }
        tabs.add(tab)
        CoreScreenUI.item(tab, icon)
    }

    private fun addHopperButton(root: DivNode) {
        val enabled = menu.junkHopperOutputEnabled()
        val button = UiComponents.div().style(
            UiStyle.builder().display(Display.FLEX).width(HOPPER_BUTTON_SIZE).height(HOPPER_BUTTON_SIZE)
                .backgroundColor(if (enabled) "#FF766042" else "#FF51473D").build()
        ).onClick { event: ClickEvent ->
            if (event.button() == 0) {
                playClickSound()
                sendMenuButton(2)
            }
        }
        hopperButton = button
        root.add(button)
        val hopperIcon = CoreScreenUI.item(button, ItemStack(Items.HOPPER))
        hopperIcon.tooltip(
            Supplier {
                listOf(
                    Items.HOPPER.defaultInstance.hoverName,
                    Component.translatable(
                        if (menu.junkHopperOutputEnabled()) {
                            "gui.ribbits_utilities.trade_box.junk_hopper_on"
                        } else {
                            "gui.ribbits_utilities.trade_box.junk_hopper_off"
                        }
                    )
                )
            }
        )
    }

    private fun getHoveredItem(mouseX: Int, mouseY: Int): ItemStack {
        for (slotIndex in menu.slots.indices) {
            val slot = menu.slots[slotIndex]
            val x = leftPos + slot.x
            val y = topPos + slot.y
            if (mouseX < x || mouseX >= x + 16 || mouseY < y || mouseY >= y + 16) continue
            if (slot.hasItem()) return slot.item
            if (menu.isJunkTab()) return ItemStack.EMPTY
            if (slotIndex < FishingPondTrade.MAX_INGREDIENTS) {
                val requirement = requirement(slotIndex) ?: return ItemStack.EMPTY
                return requirement.item().copyWithCount(requirement.count())
            }
            if (slotIndex == FishingPondTrade.MAX_INGREDIENTS) {
                return menu.selectedTrade()?.result() ?: ItemStack.EMPTY
            }
            return ItemStack.EMPTY
        }
        return ItemStack.EMPTY
    }

    private fun playClickSound() {
        minecraft?.soundManager?.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f))
    }

    private fun sendMenuButton(button: Int) {
        val client = minecraft ?: return
        client.gameMode?.handleInventoryButtonClick(menu.containerId, button)
    }

    private fun requirement(slot: Int): FishingPondTrade.Requirement? =
        menu.selectedTrade()?.requirements()?.getOrNull(slot)

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) {
        ghostSlots.forEach { ghost ->
            if (!menu.slots[ghost.slotIndex].hasItem()) ghost.item.render(graphics, mouseX, mouseY, 0.0f)
        }
    }

    private fun createGhostItem(slotIndex: Int, item: Supplier<ItemStack>) {
        val slot = menu.slots[slotIndex]
        val ghost = CoreScreenUI.item(item).ghost()
        ghost.layout(slot.x, slot.y, 16, 16)
        ghostSlots.add(GhostSlot(slotIndex, ghost))
    }

    private fun ghostIngredient(slotIndex: Int): ItemStack {
        val requirement = requirement(slotIndex) ?: return ItemStack.EMPTY
        return requirement.item().copyWithCount(requirement.count())
    }

    private data class GhostSlot(val slotIndex: Int, val item: ItemNode)

    companion object {
        private const val TAB_WIDTH = 20
        private const val TAB_HEIGHT = 20
        private const val HOPPER_BUTTON_SIZE = 18
    }
}
