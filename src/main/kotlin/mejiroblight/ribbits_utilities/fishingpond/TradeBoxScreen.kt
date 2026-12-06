package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.mejiro_core.ui.AlignItems
import mejiroblight.mejiro_core.ui.ClickEvent
import mejiroblight.mejiro_core.ui.Display
import mejiroblight.mejiro_core.ui.FlexDirection
import mejiroblight.mejiro_core.ui.JustifyContent
import mejiroblight.mejiro_core.ui.UiComponents
import mejiroblight.mejiro_core.ui.UiContainerScreen
import mejiroblight.mejiro_core.ui.UiNode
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
    init {
        imageWidth = 196
        imageHeight = 202
        inventoryLabelY = imageHeight
    }

    override fun createUi(): UiNode<*> {
        val playerSlots = ArrayList<Slot>(36)
        for (row in 0 until 3) {
            for (column in 0 until 9) {
                playerSlots.add(menu.uiSlot(TradeBoxMenu.playerInventorySlotId(row, column)))
            }
        }
        for (column in 0 until 9) {
            playerSlots.add(menu.uiSlot(TradeBoxMenu.playerHotbarSlotId(column)))
        }
        val inventoryPanel = UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.COLUMN)
                    .gap(2)
            },
            CoreScreenUI.label(Component.translatable("container.inventory")),
            UiComponents.playerInventory(
                { style ->
                    style.padding(1)
                        .backgroundColor("#FF302923")
                },
                playerSlots
            )
        )
        val clickMenuButton: (Int) -> Unit = { buttonId ->
            minecraft?.soundManager?.play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f)
            )
            minecraft?.gameMode?.handleInventoryButtonClick(menu.containerId, buttonId)
        }
        val junkPage = UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.COLUMN)
                    .flexGrow(1f)
                    .padding(4, 2, 2, 2)
                    .gap(4)
            },
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .padding(1)
                        .backgroundColor("#FF302923")
                },
                UiComponents.slotGrid(
                    (0 until JUNK_SLOT_COUNT).map { index ->
                        menu.uiSlot(TradeBoxMenu.junkSlotId(index))
                    }
                )
            ),
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.ROW)
                        .justifyContent(JustifyContent.FLEX_END)
                },
                UiComponents.state(
                    Supplier { menu.junkHopperOutputEnabled() },
                    { style ->
                        style.display(Display.FLEX)
                            .padding(1)
                            .backgroundColor(
                                if (menu.junkHopperOutputEnabled()) {
                                    "#FF766042"
                                } else {
                                    "#FF51473D"
                                }
                            )
                            .border("#FF1B1815", 1)
                    },
                    CoreScreenUI.item(ItemStack(Items.HOPPER)).tooltip(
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
                ).onClick { event: ClickEvent ->
                    if (event.button() == 0) {
                        clickMenuButton(TradeBoxMenu.HOPPER_BUTTON_ID)
                    }
                }
            )
        )
        val ingredientRows = (0 until FishingPondTrade.MAX_INGREDIENTS)
            .chunked(3)
            .map { row ->
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .flexDirection(FlexDirection.ROW)
                    },
                    *row.map { index ->
                        UiComponents.slot(
                            menu.uiSlot(TradeBoxMenu.tradeInputSlotId(index)),
                            CoreScreenUI.item(
                                Supplier {
                                    menu.selectedTrade()
                                        ?.requirements()
                                        ?.getOrNull(index)
                                        ?.let { it.item().copyWithCount(it.count()) }
                                        ?: ItemStack.EMPTY
                                }
                            ).ghost()
                        )
                    }.toTypedArray()
                )
            }
        val tradePage = UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.COLUMN)
                    .flexGrow(1f)
                    .padding(4, 2, 2, 2)
                    .gap(4)
            },
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.ROW)
                        .alignItems(AlignItems.CENTER)
                        .justifyContent(JustifyContent.CENTER)
                        .gap(4)
                },
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .flexDirection(FlexDirection.COLUMN)
                            .padding(4)
                            .backgroundColor("#FF302923")
                    },
                    *ingredientRows.toTypedArray()
                ),
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .flexDirection(FlexDirection.COLUMN)
                            .width(28)
                            .alignItems(AlignItems.CENTER)
                            .justifyContent(JustifyContent.CENTER)
                            .gap(4)
                    },
                    CoreScreenUI.label(Component.literal("->")),
                    UiComponents.progressBar(
                        { style ->
                            style.width(24)
                                .height(6)
                                .backgroundColor("#FF5A5146")
                        },
                        menu::progress,
                        menu::duration
                    )
                ),
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .padding(4)
                            .backgroundColor("#FF302923")
                    },
                    UiComponents.slot(
                        menu.uiSlot(TradeBoxMenu.TRADE_OUTPUT_SLOT_ID),
                        CoreScreenUI.item(
                            Supplier { menu.selectedTrade()?.result() ?: ItemStack.EMPTY }
                        ).ghost()
                    )
                )
            )
        )
        val page = UiComponents.condition(
            Supplier { menu.isJunkTab() },
            junkPage
        ).conditionElse(tradePage)
        return UiComponents.div(
            { style ->
                style.display(Display.FLEX)
                    .flexDirection(FlexDirection.ROW)
                    .padding(2)
                    .backgroundColor("#FF171411")
                    .gap(2)
            },
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.COLUMN)
                        .width(TAB_WIDTH)
                        .padding(4, 0, 0, 0)
                        .gap(4)
                },
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .width(TAB_WIDTH - 4)
                            .padding(2)
                            .border("#FF1B1815", 1)
                    },
                    UiComponents.state(
                        Supplier { menu.isJunkTab() },
                        { style ->
                            style.backgroundColor(
                                if (menu.isJunkTab()) "#FF302923" else "#FF766042"
                            )
                        },
                        CoreScreenUI.item(ItemStack(Items.COD)).tooltip(
                            Component.translatable("gui.ribbits_utilities.trade_box.tab_trade")
                        )
                    )
                ).onClick { event: ClickEvent ->
                    if (event.button() == 0) {
                        clickMenuButton(TradeBoxMenu.TRADE_TAB_BUTTON_ID)
                    }
                },
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .width(TAB_WIDTH - 4)
                            .padding(2)
                            .border("#FF1B1815", 1)
                    },
                    UiComponents.state(
                        Supplier { menu.isJunkTab() },
                        { style ->
                            style.backgroundColor(
                                if (menu.isJunkTab()) "#FF766042" else "#FF302923"
                            )
                        },
                        CoreScreenUI.item(ItemStack(Items.STICK)).tooltip(
                            Component.translatable("gui.ribbits_utilities.trade_box.tab_junk")
                        )
                    )
                ).onClick { event: ClickEvent ->
                    if (event.button() == 0) {
                        clickMenuButton(TradeBoxMenu.JUNK_TAB_BUTTON_ID)
                    }
                }
            ),
            UiComponents.div(
                { style ->
                    style.display(Display.FLEX)
                        .flexDirection(FlexDirection.COLUMN)
                        .flexGrow(1f)
                        .padding(1)
                        .backgroundColor("#FF383027")
                        .gap(2)
                },
                UiComponents.div(
                    { style ->
                        style.display(Display.FLEX)
                            .padding(2, 6, 2, 6)
                            .backgroundColor("#FF28231E")
                    },
                    CoreScreenUI.label(
                        Supplier {
                            if (menu.isJunkTab()) {
                                Component.translatable("gui.ribbits_utilities.trade_box.junk_title")
                            } else {
                                title
                            }
                        }
                    )
                ),
                page,
                inventoryPanel
            )
        )
    }

    override fun renderLabels(graphics: GuiGraphics, mouseX: Int, mouseY: Int) = Unit

    companion object {
        private const val TAB_WIDTH = 20
        private const val JUNK_SLOT_COUNT = 27
    }
}
