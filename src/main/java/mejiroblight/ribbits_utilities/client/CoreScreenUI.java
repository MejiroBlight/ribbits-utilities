package mejiroblight.ribbits_utilities.client;

import java.util.Objects;

import mejiroblight.mejiro_core.ui.ButtonNode;
import mejiroblight.mejiro_core.ui.ItemNode;
import mejiroblight.mejiro_core.ui.StateGetter;
import mejiroblight.mejiro_core.ui.UiComponents;
import mejiroblight.mejiro_core.ui.UiEventHandler;
import mejiroblight.mejiro_core.ui.UiNode;
import mejiroblight.mejiro_core.ui.UiStyle;
import mejiroblight.mejiro_core.ui.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class CoreScreenUI {
    public static final int TEXT_COLOR = 0xFFE7D8BF;

    private CoreScreenUI() {
    }

    public static UiStyle.Builder placed(int x, int y, int width, int height) {
        return UiStyle.builder()
                .width(width)
                .height(height)
                .margin(y, 0, 0, x);
    }

    public static void panel(
            UiNode<?> parent, int x, int y, int width, int height, int color) {
        UiNode<?> panel = UiComponents.box()
                .style(placed(x, y, width, height).backgroundColor(color).build());
        parent.add(panel);
    }

    public static void label(
            UiNode<?> parent, StateGetter<Component> text, int x, int y, int width) {
        UiNode<?> label = UiComponents.label(Objects.requireNonNull(text, "text"))
                .style(placed(x, y, width, 12)
                        .textColor(TEXT_COLOR)
                        .fontSize(9)
                        .textShadow(true)
                                .build());
        parent.add(label);
    }

    public static void label(UiNode<?> parent, Component text, int x, int y, int width) {
        label(parent, () -> text, x, y, width);
    }

    public static ButtonNode button(
            UiNode<?> parent,
            StateGetter<Component> text,
            int x,
            int y,
            int width,
            int height,
            UiEventHandler<ClickEvent> onClick) {
        StateGetter<Component> textGetter = Objects.requireNonNull(text, "text");
        UiEventHandler<ClickEvent> clickHandler = Objects.requireNonNull(onClick, "onClick");
        ButtonNode button = UiComponents.button(
                        () -> Objects.requireNonNull(
                                textGetter.get(), "button text getter returned null").getString(),
                        event -> {
                            if (event.button() == 0) {
                                clickHandler.handle(event);
                            }
                        })
                .style(placed(x, y, width, height)
                        .backgroundColor(0xFF574A39)
                        .hoverBackgroundColor(0xFF766042)
                        .textColor(TEXT_COLOR)
                        .fontSize(9)
                        .textShadow(true)
                        .build());
        parent.add(button);
        return button;
    }

    public static ButtonNode button(
            UiNode<?> parent,
            Component text,
            int x,
            int y,
            int width,
            int height,
            UiEventHandler<ClickEvent> onClick) {
        return button(parent, () -> text, x, y, width, height, onClick);
    }

    public static ItemNode item(UiNode<?> parent, ItemStack stack, int x, int y) {
        ItemNode item = UiComponents.item(stack)
                .style(placed(x, y, 16, 16).build());
        parent.add(item);
        return item;
    }
}
