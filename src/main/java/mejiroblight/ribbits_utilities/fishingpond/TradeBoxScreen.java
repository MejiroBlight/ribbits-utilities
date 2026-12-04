package mejiroblight.ribbits_utilities.fishingpond;

import java.util.List;
import java.util.Optional;

import mejiroblight.mejiro_core.ui.BoxNode;
import mejiroblight.mejiro_core.ui.UiComponents;
import mejiroblight.mejiro_core.ui.UiHost;
import mejiroblight.mejiro_core.ui.UiStyle;
import mejiroblight.ribbits_utilities.client.CoreScreenUI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class TradeBoxScreen extends AbstractContainerScreen<TradeBoxMenu> {
    private static final int TAB_WIDTH = 20;
    private static final int TAB_HEIGHT = 20;
    private static final int HOPPER_BUTTON_SIZE = 18;

    private UiHost ui;
    private BoxNode progressFill;
    private BoxNode hopperButton;

    public TradeBoxScreen(TradeBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 190;
        inventoryLabelY = 96;
    }

    @Override
    protected void init() {
        super.init();
        progressFill = null;
        hopperButton = null;

        BoxNode root = UiComponents.box().style(UiStyle.builder()
                .width(imageWidth + TAB_WIDTH)
                .height(imageHeight)
                .build());
        CoreScreenUI.panel(root, 0, 0, imageWidth, imageHeight, 0xFF171411);
        CoreScreenUI.panel(root, 1, 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        CoreScreenUI.panel(root, 2, 2, imageWidth - 4, 13, 0xFF28231E);
        CoreScreenUI.panel(root, 6, 105, 164, 80, 0xFF302923);

        if (menu.isJunkTab()) {
            CoreScreenUI.panel(root, 6, 30, 164, 56, 0xFF302923);
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 9; column++) {
                    addSlotBackground(root, 8 + column * 18, 32 + row * 18);
                }
            }
        } else {
            CoreScreenUI.panel(root, 24, 21, 64, 64, 0xFF302923);
            CoreScreenUI.panel(root, 89, 47, 28, 14, 0xFF332C25);
            CoreScreenUI.panel(root, 119, 40, 28, 28, 0xFF302923);
            for (int slot = 0; slot < FishingPondTrade.MAX_INGREDIENTS; slot++) {
                addSlotBackground(root, 30 + slot % 3 * 18, 27 + slot / 3 * 18);
            }
            addSlotBackground(root, 124, 45);
            CoreScreenUI.panel(root, 91, 52, 24, 6, 0xFF5A5146);
            progressFill = UiComponents.box().style(CoreScreenUI.placed(91, 52, 0, 6)
                    .backgroundColor(0xFF71B84A)
                    .build());
            root.add(progressFill);
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlotBackground(root, 8 + column * 18, 108 + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlotBackground(root, 8 + column * 18, 166);
        }

        Component header = menu.isJunkTab()
                ? Component.translatable("gui.ribbits_utilities.trade_box.junk_title")
                : title;
        CoreScreenUI.label(root, header, 8, 6, 90);
        addTab(root, imageWidth - 1, 8, new ItemStack(Items.COD), !menu.isJunkTab(), 0);
        addTab(root, imageWidth - 1, 28, new ItemStack(Items.STICK), menu.isJunkTab(), 1);
        if (menu.isJunkTab()) {
            addHopperButton(root);
        }

        ui = new UiHost(root);
        ui.layout(leftPos, topPos, imageWidth + TAB_WIDTH, imageHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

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
        if (progressFill != null) {
            int progressWidth = menu.duration() <= 0 ? 0
                    : Math.min(24, Math.max(0, menu.progress() * 24 / menu.duration()));
            progressFill.style(CoreScreenUI.placed(91, 52, progressWidth, 6)
                    .backgroundColor(0xFF71B84A)
                    .build());
            ui.layout(leftPos, topPos, imageWidth + TAB_WIDTH, imageHeight);
        }
        if (hopperButton != null) {
            hopperButton.style(CoreScreenUI.placed(
                            151, 86, HOPPER_BUTTON_SIZE, HOPPER_BUTTON_SIZE)
                    .backgroundColor(menu.junkHopperOutputEnabled() ? 0xFF766042 : 0xFF51473D)
                    .build());
        }
        ui.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return ui.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    private void addTab(
            BoxNode root, int x, int y, ItemStack icon, boolean selected, int menuButton) {
        BoxNode tab = UiComponents.box()
                .style(CoreScreenUI.placed(x, y, TAB_WIDTH, TAB_HEIGHT)
                        .backgroundColor(selected ? 0xFF766042 : 0xFF51473D)
                        .build())
                .onClick(event -> {
                    if (event.button() != 0) {
                        return;
                    }
                    playClickSound();
                    sendMenuButton(menuButton);
                });
        root.add(tab);
        CoreScreenUI.item(tab, icon, 2, 2);
    }

    private void addHopperButton(BoxNode root) {
        boolean enabled = menu.junkHopperOutputEnabled();
        hopperButton = UiComponents.box()
                .style(CoreScreenUI.placed(151, 86, HOPPER_BUTTON_SIZE, HOPPER_BUTTON_SIZE)
                        .backgroundColor(enabled ? 0xFF766042 : 0xFF51473D)
                        .build())
                .onClick(event -> {
                    if (event.button() != 0) {
                        return;
                    }
                    playClickSound();
                    sendMenuButton(2);
                });
        root.add(hopperButton);
        CoreScreenUI.item(hopperButton, new ItemStack(Items.HOPPER), 1, 1);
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

    private void addSlotBackground(BoxNode root, int x, int y) {
        CoreScreenUI.panel(root, x - 1, y - 1, 18, 18, 0xFF1B1815);
        CoreScreenUI.panel(root, x, y, 16, 16, 0xFF51473D);
    }

    private boolean isHopperButtonHovered(double mouseX, double mouseY) {
        return menu.isJunkTab()
                && isWithin(mouseX, mouseY, leftPos + 151, topPos + 86,
                        HOPPER_BUTTON_SIZE, HOPPER_BUTTON_SIZE);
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

    private FishingPondTrade.Requirement requirement(int slot) {
        FishingPondTrade trade = menu.selectedTrade();
        if (trade == null || slot >= trade.requirements().size()) {
            return null;
        }
        return trade.requirements().get(slot);
    }

    private static boolean isWithin(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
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

    private void renderGhostItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 0.45F);
        try {
            graphics.renderItem(stack, x, y);
        } finally {
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
