package mejiroblight.ribbits_utilities.performancestand;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import mejiroblight.ribbits_utilities.client.LDLib2ScreenUI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class PerformanceStandFuelScreen extends AbstractContainerScreen<PerformanceStandFuelMenu> {
    private ModularUI modularUI;

    public PerformanceStandFuelScreen(PerformanceStandFuelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 72;
    }

    @Override
    protected void init() {
        disposeUI();
        super.init();

        UIElement root = LDLib2ScreenUI.root(this);
        addPanel(root, leftPos, topPos, imageWidth, imageHeight, 0xFF171411);
        addPanel(root, leftPos + 1, topPos + 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        addPanel(root, leftPos + 2, topPos + 2, imageWidth - 4, 13, 0xFF28231E);
        addPanel(root, leftPos + 79, topPos + 34, 18, 18, 0xFF1B1815);
        addPanel(root, leftPos + 80, topPos + 35, 16, 16, 0xFF51473D);
        addPanel(root, leftPos + 6, topPos + 81, 164, 80, 0xFF302923);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addPanel(root, leftPos + 7 + column * 18, topPos + 83 + row * 18, 18, 18, 0xFF1B1815);
                addPanel(root, leftPos + 8 + column * 18, topPos + 84 + row * 18, 16, 16, 0xFF51473D);
            }
        }
        for (int column = 0; column < 9; column++) {
            addPanel(root, leftPos + 7 + column * 18, topPos + 141, 18, 18, 0xFF1B1815);
            addPanel(root, leftPos + 8 + column * 18, topPos + 142, 16, 16, 0xFF51473D);
        }

        modularUI = ModularUI.of(UI.of(root));
        modularUI.setScreenAndInit(this);
        addRenderableWidget(modularUI.getWidget());
    }

    @Override
    public void removed() {
        disposeUI();
        super.removed();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.slots.get(0).hasItem()) {
            ItemStack ghost = Items.COOKED_COD.getDefaultInstance();
            graphics.setColor(1.0F, 1.0F, 1.0F, 0.4F);
            try {
                graphics.renderItem(ghost, 80, 35);
            } finally {
                graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
    }

    private void addPanel(UIElement root, int x, int y, int width, int height, int color) {
        LDLib2ScreenUI.panel(root, x, y, width, height, color);
    }

    private void disposeUI() {
        if (modularUI != null) {
            modularUI.onRemoved();
            modularUI = null;
        }
    }
}
