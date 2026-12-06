package mejiroblight.ribbits_utilities.client

import mejiroblight.mejiro_core.ui.ButtonNode
import mejiroblight.mejiro_core.ui.ClickEvent
import mejiroblight.mejiro_core.ui.DivNode
import mejiroblight.mejiro_core.ui.ItemNode
import mejiroblight.mejiro_core.ui.UiComponents
import mejiroblight.mejiro_core.ui.UiNode
import mejiroblight.mejiro_core.ui.UiStyle
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import java.util.Objects
import java.util.function.Supplier

object CoreScreenUI {
    const val TEXT_COLOR = "#FFE7D8BF"

    @JvmStatic
    fun label(text: Supplier<Component>) =
        UiComponents.label(Objects.requireNonNull(text, "text"))
            .style(
                UiStyle.builder()
                    .textColor(TEXT_COLOR)
                    .fontSize(9)
                    .textShadow(true)
                    .build()
            )

    @JvmStatic
    fun label(text: Component) = label(Supplier { text })

    @JvmStatic
    fun button(
        text: Supplier<Component>,
        onClick: (ClickEvent) -> Unit
    ): ButtonNode {
        val textGetter = Objects.requireNonNull(text, "text")
        val clickHandler = Objects.requireNonNull(onClick, "onClick")
        return UiComponents.button(
            Supplier { Objects.requireNonNull(textGetter.get(), "button text getter returned null").string },
            { event -> if (event.button() == 0) clickHandler(event) }
        ).style(
            UiStyle.builder()
                .backgroundColor("#FF574A39")
                .hoverBackgroundColor("#FF766042")
                .textColor(TEXT_COLOR)
                .fontSize(9)
                .textShadow(true)
                .build()
        )
    }

    @JvmStatic
    fun button(text: Component, onClick: (ClickEvent) -> Unit): ButtonNode =
        button(Supplier { text }, onClick)

    @JvmStatic
    fun button(
        text: Supplier<Component>,
        width: Int,
        onClick: (ClickEvent) -> Unit
    ): ButtonNode {
        val textGetter = Objects.requireNonNull(text, "text")
        val clickHandler = Objects.requireNonNull(onClick, "onClick")
        return UiComponents.button(
            Supplier { Objects.requireNonNull(textGetter.get(), "button text getter returned null").string },
            { event -> if (event.button() == 0) clickHandler(event) }
        ).style(
            UiStyle.builder()
                .width(width)
                .padding(4, 8, 4, 8)
                .backgroundColor("#FF574A39")
                .hoverBackgroundColor("#FF766042")
                .textColor(TEXT_COLOR)
                .fontSize(9)
                .textShadow(true)
                .build()
        )
    }

    @JvmStatic
    fun button(text: Component, width: Int, onClick: (ClickEvent) -> Unit): ButtonNode =
        button(Supplier { text }, width, onClick)

    @JvmStatic
    fun item(stack: ItemStack): ItemNode = item(Supplier { Objects.requireNonNull(stack, "stack") })

    @JvmStatic
    fun item(stack: Supplier<ItemStack>): ItemNode =
        UiComponents.item(Objects.requireNonNull(stack, "stack"))
            .style(UiStyle.builder().width(16).height(16).build())

    @JvmStatic
    fun item(parent: UiNode<*>, stack: ItemStack): ItemNode {
        val item = item(stack)
        parent.add(item)
        return item
    }

    @JvmStatic
    fun itemSlot(stack: ItemStack): DivNode {
        val slot = UiComponents.div().style(
            UiStyle.builder()
                .display(mejiroblight.mejiro_core.ui.Display.FLEX)
                .padding(1)
                .backgroundColor("#FF51473D")
                .border("#FF1B1815", 1)
                .build()
        )
        slot.add(item(stack))
        return slot
    }
}
