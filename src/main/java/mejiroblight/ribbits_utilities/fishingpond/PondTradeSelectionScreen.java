package mejiroblight.ribbits_utilities.fishingpond;

import java.util.ArrayList;
import java.util.List;

import mejiroblight.mejiro_core.ui.BoxNode;
import mejiroblight.mejiro_core.ui.ScrollNode;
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
import net.minecraft.world.item.ItemStack;

public class PondTradeSelectionScreen extends AbstractContainerScreen<PondTradeSelectionMenu> {
    private static final int CARD_HEIGHT = 48;
    private static final int CARD_GAP = 5;
    private static final int ACTION_BUTTON_WIDTH = 96;
    private static final int ACTION_BUTTON_HEIGHT = 22;

    private UiHost ui;
    private ScrollNode tradeList;
    private final List<BoxNode> cards = new ArrayList<>();
    private int displayedSelectedIndex = -1;
    private int committedSelectedIndex = -1;

    public PondTradeSelectionScreen(PondTradeSelectionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 328;
        imageHeight = 224;
        inventoryLabelY = imageHeight;
    }

    @Override
    protected void init() {
        super.init();
        cards.clear();
        tradeList = null;
        displayedSelectedIndex = menu.selectedIndex();
        committedSelectedIndex = menu.committedSelectedIndex();

        BoxNode root = UiComponents.box().style(UiStyle.builder()
                .width(imageWidth)
                .height(imageHeight)
                .backgroundColor(0xFF171411)
                .build());
        CoreScreenUI.panel(root, 1, 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        CoreScreenUI.panel(root, 2, 2, imageWidth - 4, 25, 0xFF28231E);
        CoreScreenUI.label(root, title, 12, 8, 156);

        int listWidth = imageWidth - 24;
        int listHeight = imageHeight - 82;
        if (menu.tradeCount() == 0) {
            CoreScreenUI.label(
                    root,
                    Component.translatable("gui.ribbits_utilities.no_trades"),
                    16,
                    42,
                    200);
        } else {
            tradeList = UiComponents.scroll().scrollStep(CARD_HEIGHT + CARD_GAP)
                    .style(CoreScreenUI.placed(12, 32, listWidth, listHeight)
                            .gap(CARD_GAP)
                            .build());
            root.add(tradeList);
            int cardWidth = listWidth - 12;
            for (int index = 0; index < menu.tradeCount(); index++) {
                cards.add(createTradeCard(index, cardWidth));
            }
            updateCardSelection();
        }

        int actionY = imageHeight - ACTION_BUTTON_HEIGHT - 8;
        int actionStartX = (imageWidth - ACTION_BUTTON_WIDTH * 2 - 8) / 2;
        CoreScreenUI.button(
                root,
                Component.translatable("gui.ribbits_utilities.pond_trade_selection.apply"),
                actionStartX,
                actionY,
                ACTION_BUTTON_WIDTH,
                ACTION_BUTTON_HEIGHT,
                event -> {
                    clickMenuButton(PondTradeSelectionMenu.applySelectionButtonId(displayedSelectedIndex));
                    committedSelectedIndex = displayedSelectedIndex;
                    onClose();
                });
        CoreScreenUI.button(
                root,
                Component.translatable("gui.ribbits_utilities.pond_trade_selection.cancel"),
                actionStartX + ACTION_BUTTON_WIDTH + 8,
                actionY,
                ACTION_BUTTON_WIDTH,
                ACTION_BUTTON_HEIGHT,
                event -> {
                    clickMenuButton(PondTradeSelectionMenu.CANCEL_BUTTON_ID);
                    displayedSelectedIndex = committedSelectedIndex;
                    updateCardSelection();
                    onClose();
                });

        ui = new UiHost(root);
        ui.layout(leftPos, topPos, imageWidth, imageHeight);
    }

    private BoxNode createTradeCard(int index, int cardWidth) {
        BoxNode card = UiComponents.box().style(UiStyle.builder()
                .width(cardWidth)
                .height(CARD_HEIGHT)
                .backgroundColor(0xFF171411)
                .build())
                .onClick(event -> {
                    if (event.button() != 0) {
                        return;
                    }
                    displayedSelectedIndex = displayedSelectedIndex == index ? -1 : index;
                    clickMenuButton(PondTradeSelectionMenu.TRADE_BUTTON_OFFSET + index);
                    updateCardSelection();
                    event.stopPropagation();
                });
        tradeList.add(card);
        CoreScreenUI.panel(card, 1, 1, cardWidth - 2, CARD_HEIGHT - 2, 0xFF383027);
        CoreScreenUI.label(
                card,
                Component.translatable("gui.ribbits_utilities.trade_number", index + 1),
                8,
                6,
                cardWidth - 16);

        FishingPondTrade trade = menu.trade(index);
        List<FishingPondTrade.Requirement> requirements = trade.requirements();
        for (int slot = 0; slot < requirements.size(); slot++) {
            FishingPondTrade.Requirement requirement = requirements.get(slot);
            int itemX = 8 + slot * 18;
            int itemY = 24;
            addSlotBackground(card, itemX - 1, itemY - 1);
            CoreScreenUI.item(
                    card,
                    requirement.item().copyWithCount(requirement.count()),
                    itemX,
                    itemY);
        }

        CoreScreenUI.label(card, Component.literal("->"), cardWidth - 70, 26, 28);
        int outputX = cardWidth - 38;
        int outputY = 24;
        addSlotBackground(card, outputX - 1, outputY - 1);
        CoreScreenUI.item(card, trade.result(), outputX, outputY);
        return card;
    }

    private void updateCardSelection() {
        for (int index = 0; index < cards.size(); index++) {
            int color = index == displayedSelectedIndex ? 0xFFD5A64E : 0xFF171411;
            cards.get(index).style(UiStyle.builder()
                    .width(imageWidth - 36)
                    .height(CARD_HEIGHT)
                    .backgroundColor(color)
                    .build());
        }
    }

    private void addSlotBackground(BoxNode parent, int x, int y) {
        CoreScreenUI.panel(parent, x, y, 18, 18, 0xFF1B1815);
        CoreScreenUI.panel(parent, x + 1, y + 1, 16, 16, 0xFF51473D);
    }

    private void clickMenuButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        ItemStack hoveredStack = getHoveredStack(mouseX, mouseY);
        if (!hoveredStack.isEmpty()) {
            graphics.renderTooltip(font, hoveredStack, mouseX, mouseY);
        }
    }

    private ItemStack getHoveredStack(int mouseX, int mouseY) {
        if (tradeList == null || mouseY < topPos + 32
                || mouseY >= topPos + 32 + imageHeight - 82) {
            return ItemStack.EMPTY;
        }
        int listX = leftPos + 12;
        int listY = topPos + 32;
        int cardWidth = imageWidth - 36;
        for (int index = 0; index < menu.tradeCount(); index++) {
            int cardY = listY + index * (CARD_HEIGHT + CARD_GAP) - tradeList.scrollOffset();
            FishingPondTrade trade = menu.trade(index);
            List<FishingPondTrade.Requirement> requirements = trade.requirements();
            for (int slot = 0; slot < requirements.size(); slot++) {
                int itemX = listX + 8 + slot * 18;
                int itemY = cardY + 24;
                if (isWithin(mouseX, mouseY, itemX, itemY, 16, 16)) {
                    FishingPondTrade.Requirement requirement = requirements.get(slot);
                    return requirement.item().copyWithCount(requirement.count());
                }
            }
            int outputX = listX + cardWidth - 38;
            if (isWithin(mouseX, mouseY, outputX, cardY + 24, 16, 16)) {
                return trade.result();
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean isWithin(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return ui.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(
            double mouseX, double mouseY, double horizontalScroll, double verticalScroll) {
        return ui.mouseScrolled(mouseX, mouseY, verticalScroll)
                || super.mouseScrolled(mouseX, mouseY, horizontalScroll, verticalScroll);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ui.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }
}
