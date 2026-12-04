package mejiroblight.ribbits_utilities.client;

import java.util.function.Consumer;

import org.appliedenergistics.yoga.YogaPositionType;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.LayoutStyle;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class LDLib2ScreenUI {
    public static final int TEXT_COLOR = 0xFFE7D8BF;

    private LDLib2ScreenUI() {
    }

    public static UIElement root(Screen screen) {
        return new UIElement()
                .layout(layout -> layout.width(screen.width).height(screen.height))
                .setAllowHitTest(false);
    }

    public static UIElement panel(UIElement parent, int x, int y, int width, int height, int color) {
        UIElement panel = new UIElement();
        panel.layout(layout -> absolute(layout, x, y, width, height));
        panel.style(style -> style.background(new ColorRectTexture(color)));
        panel.setAllowHitTest(false);
        parent.addChild(panel);
        return panel;
    }

    public static Label label(UIElement parent, Component text, int x, int y, int width) {
        Label label = new Label();
        label.setText(text);
        label.layout(layout -> absolute(layout, x, y, width, 12));
        label.textStyle(style -> style
                .textColor(TEXT_COLOR)
                .fontSize(9)
                .textShadow(true));
        label.setAllowHitTest(false);
        parent.addChild(label);
        return label;
    }

    public static Button button(
            UIElement parent,
            Component text,
            int x,
            int y,
            int width,
            int height,
            Consumer<com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent> onClick) {
        Button button = new Button();
        button.setText(text);
        button.layout(layout -> absolute(layout, x, y, width, height));
        button.buttonStyle(style -> style
                .baseTexture(new ColorRectTexture(0xFF574A39))
                .hoverTexture(new ColorRectTexture(0xFF766042))
                .pressedTexture(new ColorRectTexture(0xFF40362D)));
        button.textStyle(style -> style
                .textColor(TEXT_COLOR)
                .fontSize(9)
                .textShadow(true)
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
        button.setOnClick(onClick::accept);
        parent.addChild(button);
        return button;
    }

    public static UIElement item(UIElement parent, ItemStack stack, int x, int y) {
        UIElement item = new UIElement();
        item.layout(layout -> absolute(layout, x, y, 16, 16));
        ItemStack copy = stack.copy();
        item.style(style -> style.background(new ItemStackTexture(copy)));
        parent.addChild(item);
        if (copy.getCount() > 1) {
            Label count = new Label();
            count.setText(Component.literal(Integer.toString(copy.getCount())));
            count.layout(layout -> absolute(layout, 0, 8, 16, 8));
            count.textStyle(style -> style
                    .textColor(0xFFFFFFFF)
                    .fontSize(7)
                    .textShadow(true)
                    .textAlignHorizontal(Horizontal.RIGHT)
                    .textAlignVertical(Vertical.BOTTOM));
            count.setAllowHitTest(false);
            item.addChild(count);
        }
        return item;
    }

    public static void absolute(LayoutStyle layout, int x, int y, int width, int height) {
        layout.positionType(YogaPositionType.ABSOLUTE)
                .left(x)
                .top(y)
                .width(width)
                .height(height);
    }
}
