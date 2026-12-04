package mejiroblight.ribbits_utilities.fishingpond;

import java.util.List;
import java.util.Optional;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;

import mejiroblight.ribbits_utilities.client.LDLib2ScreenUI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

public class TradeBoxScreen extends AbstractContainerScreen<TradeBoxMenu> {
    private static final int MOTIVATION_BAR_WIDTH = 64;
    private static final int TAB_WIDTH = 20;
    private static final int TAB_HEIGHT = 20;
    private static final int HOPPER_BUTTON_SIZE = 18;

    private ModularUI modularUI;
    private UIElement progressFill;
    private UIElement motivationFill;

    public TradeBoxScreen(TradeBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 190;
        inventoryLabelY = 96;
    }

    @Override
    protected void init() {
        disposeUI();
        super.init();

        UIElement root = LDLib2ScreenUI.root(this);
        addPanel(root, leftPos, topPos, imageWidth, imageHeight, 0xFF171411);
        addPanel(root, leftPos + 1, topPos + 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        addPanel(root, leftPos + 2, topPos + 2, imageWidth - 4, 13, 0xFF28231E);
        addPanel(root, leftPos + 6, topPos + 105, 164, 80, 0xFF302923);

        if (menu.isJunkTab()) {
            addPanel(root, leftPos + 6, topPos + 30, 164, 56, 0xFF302923);
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 9; column++) {
                    addSlotBackground(root, leftPos + 8 + column * 18, topPos + 32 + row * 18);
                }
            }
        } else {
            addPanel(root, leftPos + 24, topPos + 21, 64, 64, 0xFF302923);
            addPanel(root, leftPos + 89, topPos + 47, 28, 14, 0xFF332C25);
            addPanel(root, leftPos + 119, topPos + 40, 28, 28, 0xFF302923);
            for (int slot = 0; slot < FishingPondTrade.MAX_INGREDIENTS; slot++) {
                addSlotBackground(
                        root,
                        leftPos + 30 + slot % 3 * 18,
                        topPos + 27 + slot / 3 * 18);
            }
            addSlotBackground(root, leftPos + 124, topPos + 45);
            progressFill = addProgressIndicator(root);
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotBackground(root, leftPos + 8 + column * 18, topPos + 108 + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlotBackground(root, leftPos + 8 + column * 18, topPos + 166);
        }

        Component header = menu.isJunkTab()
                ? Component.translatable("gui.ribbits_utilities.trade_box.junk_title")
                : title;
        LDLib2ScreenUI.label(root, header, leftPos + 8, topPos + 6, 90);
        if (!menu.isJunkTab()) {
            LDLib2ScreenUI.label(
                    root,
                    Component.translatable("gui.ribbits_utilities.motivation_short"),
                    leftPos + 72,
                    topPos + 5,
                    32);
            addPanel(root, leftPos + 104, topPos + 7, MOTIVATION_BAR_WIDTH, 6, 0xFF5A5146);
            motivationFill = addPanel(root, leftPos + 104, topPos + 7, 0, 6, 0xFFD5A64E);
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
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTabs(graphics);
        if (menu.isJunkTab()) {
            renderHopperButton(graphics);
        }

        ItemStack hoveredItem = getHoveredItem(mouseX, mouseY);
        if (!hoveredItem.isEmpty()) {
            graphics.renderTooltip(font, hoveredItem, mouseX, mouseY);
        } else if (isHopperButtonHovered(mouseX, mouseY)) {
            graphics.renderTooltip(
                    font,
                    List.of(
                            Items.HOPPER.getDefaultInstance().getHoverName(),
                            Component.translatable(menu.junkHopperOutputEnabled()
                                    ? "gui.ribbits_utilities.trade_box.junk_hopper_on"
                                    : "gui.ribbits_utilities.trade_box.junk_hopper_off")),
                    Optional.empty(),
                    mouseX,
                    mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (menu.isJunkTab()) {
            return;
        }

        int maxMotivation = Math.max(1, menu.maxMotivation());
        int motivationWidth = Math.min(
                MOTIVATION_BAR_WIDTH,
                Math.max(0, menu.motivation() * MOTIVATION_BAR_WIDTH / maxMotivation));
        motivationFill.layout(layout -> layout.width(motivationWidth));

        int progressWidth = menu.duration() <= 0 ? 0
                : Math.min(24, Math.max(0, menu.progress() * 24 / menu.duration()));
        progressFill.layout(layout -> layout.width(progressWidth));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isTradeTabHovered(mouseX, mouseY)) {
            playClickSound();
            sendMenuButton(0);
            return true;
        }
        if (button == 0 && isJunkTabHovered(mouseX, mouseY)) {
            playClickSound();
            sendMenuButton(1);
            return true;
        }
        if (button == 0 && isHopperButtonHovered(mouseX, mouseY)) {
            playClickSound();
            sendMenuButton(2);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void renderTabs(GuiGraphics graphics) {
        renderTab(graphics, tradeTabX(), tabY(), new ItemStack(Items.COD), !menu.isJunkTab());
        renderTab(graphics, junkTabX(), tabY() + TAB_HEIGHT,
                new ItemStack(Items.STICK), menu.isJunkTab());
    }

    private void renderTab(GuiGraphics graphics, int x, int y, ItemStack icon, boolean selected) {
        graphics.fill(x, y, x + TAB_WIDTH, y + TAB_HEIGHT, 0xFF171411);
        graphics.fill(x + 1, y + 1, x + TAB_WIDTH - 1, y + TAB_HEIGHT - 1,
                selected ? 0xFF766042 : 0xFF51473D);
        graphics.renderItem(icon, x + 2, y + 2);
    }

    private void renderHopperButton(GuiGraphics graphics) {
        int x = hopperButtonX();
        int y = hopperButtonY();
        boolean enabled = menu.junkHopperOutputEnabled();
        int alpha = enabled ? 0xFF000000 : 0x80000000;
        graphics.fill(x, y, x + HOPPER_BUTTON_SIZE, y + HOPPER_BUTTON_SIZE, alpha | 0x00171411);
        graphics.fill(x + 1, y + 1, x + HOPPER_BUTTON_SIZE - 1, y + HOPPER_BUTTON_SIZE - 1,
                alpha | (enabled ? 0x00766042 : 0x0051473D));
        if (!enabled) {
            graphics.setColor(1.0F, 1.0F, 1.0F, 0.5F);
        }
        try {
            graphics.renderItem(new ItemStack(Items.HOPPER), x + 1, y + 1);
        } finally {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private ItemStack getHoveredItem(int mouseX, int mouseY) {
        for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            if (mouseX < x || mouseX >= x + 16 || mouseY < y || mouseY >= y + 16) {
                continue;
            }
            if (slot.hasItem()) {
                return slot.getItem();
            }
            if (menu.isJunkTab()) {
                return ItemStack.EMPTY;
            }
            if (slotIndex < FishingPondTrade.MAX_INGREDIENTS) {
                FishingPondTrade.Requirement requirement = requirement(slotIndex);
                return requirement == null
                        ? ItemStack.EMPTY
                        : requirement.item().copyWithCount(requirement.count());
            }
            if (slotIndex == FishingPondTrade.MAX_INGREDIENTS && menu.selectedTrade() != null) {
                return menu.selectedTrade().result();
            }
            return ItemStack.EMPTY;
        }
        return ItemStack.EMPTY;
    }

    private int tradeTabX() {
        return leftPos + imageWidth - 1;
    }

    private int junkTabX() {
        return tradeTabX();
    }

    private int tabY() {
        return topPos + 8;
    }

    private int hopperButtonX() {
        return leftPos + 151;
    }

    private int hopperButtonY() {
        return topPos + 86;
    }

    private boolean isTradeTabHovered(double mouseX, double mouseY) {
        return isWithin(mouseX, mouseY, tradeTabX(), tabY(), TAB_WIDTH, TAB_HEIGHT);
    }

    private boolean isJunkTabHovered(double mouseX, double mouseY) {
        return isWithin(mouseX, mouseY, junkTabX(), tabY() + TAB_HEIGHT, TAB_WIDTH, TAB_HEIGHT);
    }

    private boolean isHopperButtonHovered(double mouseX, double mouseY) {
        return menu.isJunkTab()
                && isWithin(mouseX, mouseY, hopperButtonX(), hopperButtonY(),
                        HOPPER_BUTTON_SIZE, HOPPER_BUTTON_SIZE);
    }

    private static boolean isWithin(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void playClickSound() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private void sendMenuButton(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    private void addSlotBackground(UIElement root, int x, int y) {
        addPanel(root, x - 1, y - 1, 18, 18, 0xFF1B1815);
        addPanel(root, x, y, 16, 16, 0xFF51473D);
    }

    private UIElement addPanel(UIElement root, int x, int y, int width, int height, int color) {
        return LDLib2ScreenUI.panel(root, x, y, width, height, color);
    }

    private UIElement addProgressIndicator(UIElement root) {
        addPanel(root, leftPos + 91, topPos + 52, 24, 6, 0xFF5A5146);
        return addPanel(root, leftPos + 91, topPos + 52, 0, 6, 0xFF71B84A);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (menu.isJunkTab()) {
            return;
        }
        for (int slotIndex = 0; slotIndex < FishingPondTrade.MAX_INGREDIENTS; slotIndex++) {
            FishingPondTrade.Requirement requirement = requirement(slotIndex);
            if (requirement != null) {
                renderGhostItemIfEmpty(
                        graphics,
                        slotIndex,
                        requirement.item(),
                        requirement.item().copyWithCount(requirement.count()));
            }
        }

        ItemStack expected = menu.selectedTrade() == null ? ItemStack.EMPTY : menu.selectedTrade().result();
        if (!expected.isEmpty()) {
            renderGhostItemIfEmpty(
                    graphics,
                    FishingPondTrade.MAX_INGREDIENTS,
                    expected,
                    expected);
        }
    }

    private void renderGhostItemIfEmpty(
            GuiGraphics graphics, int menuSlotIndex, ItemStack icon, ItemStack decorations) {
        Slot slot = menu.slots.get(menuSlotIndex);
        if (slot.hasItem()) {
            return;
        }

        renderGhostItem(graphics, icon, slot.x, slot.y);
        graphics.renderItemDecorations(font, decorations, slot.x, slot.y);
    }

    private FishingPondTrade.Requirement requirement(int slot) {
        FishingPondTrade trade = menu.selectedTrade();
        if (trade == null || slot >= trade.requirements().size()) {
            return null;
        }
        return trade.requirements().get(slot);
    }

    private void renderGhostItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 0.45F);
        try {
            graphics.renderItem(stack, x, y);
        } finally {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private void disposeUI() {
        if (modularUI != null) {
            modularUI.onRemoved();
            modularUI = null;
        }
    }
}
