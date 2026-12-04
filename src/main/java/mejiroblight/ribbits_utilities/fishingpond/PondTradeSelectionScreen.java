package mejiroblight.ribbits_utilities.fishingpond;

import java.util.ArrayList;
import java.util.List;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;

import mejiroblight.ribbits_utilities.client.LDLib2ScreenUI;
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
    private static final int MOTIVATION_BAR_WIDTH = 88;
    private static final int ACTION_BUTTON_WIDTH = 96;
    private static final int ACTION_BUTTON_HEIGHT = 22;

    private ModularUI modularUI;
    private UIElement motivationFill;
    private UIElement tradeList;
    private final List<UIElement> cards = new ArrayList<>();
    private int displayedSelectedIndex = -1;
    private int committedSelectedIndex = -1;
    private int listScroll;

    public PondTradeSelectionScreen(PondTradeSelectionMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 328;
        imageHeight = 224;
        inventoryLabelY = imageHeight;
    }

    @Override
    protected void init() {
        disposeUI();
        super.init();
        cards.clear();
        tradeList = null;
        listScroll = 0;
        displayedSelectedIndex = menu.selectedIndex();
        committedSelectedIndex = menu.committedSelectedIndex();

        UIElement root = LDLib2ScreenUI.root(this);
        addPanel(root, leftPos, topPos, imageWidth, imageHeight, 0xFF171411);
        addPanel(root, leftPos + 1, topPos + 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        addPanel(root, leftPos + 2, topPos + 2, imageWidth - 4, 25, 0xFF28231E);
        LDLib2ScreenUI.label(root, title, leftPos + 12, topPos + 8, 156);
        LDLib2ScreenUI.label(
                root,
                Component.translatable("gui.ribbits_utilities.motivation"),
                leftPos + 174,
                topPos + 8,
                72);
        addPanel(root, leftPos + 228, topPos + 10, MOTIVATION_BAR_WIDTH, 6, 0xFF5A5146);
        motivationFill = addPanel(root, leftPos + 228, topPos + 10, 0, 6, 0xFFD5A64E);

        int listX = leftPos + 12;
        int listY = topPos + 32;
        int listWidth = imageWidth - 24;
        int listHeight = imageHeight - 82;
        if (menu.tradeCount() == 0) {
            LDLib2ScreenUI.label(
                    root,
                    Component.translatable("gui.ribbits_utilities.no_trades"),
                    leftPos + 16,
                    topPos + 42,
                    200);
        } else {
            tradeList = new UIElement();
            tradeList.layout(layout -> LDLib2ScreenUI.absolute(layout, listX, listY, listWidth, listHeight));
            tradeList.setOverflowVisible(false);
            root.addChild(tradeList);
            int cardWidth = listWidth - 12;
            for (int index = 0; index < menu.tradeCount(); index++) {
                cards.add(createTradeCard(index, cardWidth));
            }
            updateCardSelection();
            updateCardPositions();
        }

        int actionY = topPos + imageHeight - ACTION_BUTTON_HEIGHT - 8;
        int actionStartX = leftPos + (imageWidth - ACTION_BUTTON_WIDTH * 2 - 8) / 2;
        LDLib2ScreenUI.button(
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
        LDLib2ScreenUI.button(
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

        modularUI = ModularUI.of(UI.of(root));
        modularUI.setScreenAndInit(this);
        addRenderableWidget(modularUI.getWidget());
    }

    private UIElement createTradeCard(int index, int cardWidth) {
        UIElement card = new UIElement();
        card.style(style -> style.background(new ColorRectTexture(0xFF171411)));
        card.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button != 0) {
                return;
            }
            displayedSelectedIndex = displayedSelectedIndex == index ? -1 : index;
            clickMenuButton(PondTradeSelectionMenu.TRADE_BUTTON_OFFSET + index);
            updateCardSelection();
            event.stopPropagation();
        });
        tradeList.addChild(card);
        addPanel(card, 1, 1, cardWidth - 2, CARD_HEIGHT - 2, 0xFF383027);
        addLabel(card, Component.translatable("gui.ribbits_utilities.trade_number", index + 1), 8, 6, cardWidth - 16);

        FishingPondTrade trade = menu.trade(index);
        List<FishingPondTrade.Requirement> requirements = trade.requirements();
        for (int slot = 0; slot < requirements.size(); slot++) {
            FishingPondTrade.Requirement requirement = requirements.get(slot);
            int itemX = 8 + slot * 18;
            int itemY = 24;
            addSlotBackground(card, itemX - 1, itemY - 1);
            LDLib2ScreenUI.item(card, requirement.item().copyWithCount(requirement.count()), itemX, itemY);
        }

        addLabel(card, Component.literal("->"), cardWidth - 70, 26, 28);
        int outputX = cardWidth - 38;
        int outputY = 24;
        addSlotBackground(card, outputX - 1, outputY - 1);
        ItemStack result = trade.result();
        LDLib2ScreenUI.item(card, result, outputX, outputY);
        return card;
    }

    private void updateCardSelection() {
        for (int index = 0; index < cards.size(); index++) {
            int color = index == displayedSelectedIndex ? 0xFFD5A64E : 0xFF171411;
            cards.get(index).style(style -> style.background(new ColorRectTexture(color)));
        }
    }

    private void updateCardPositions() {
        for (int index = 0; index < cards.size(); index++) {
            int y = index * (CARD_HEIGHT + CARD_GAP) - listScroll;
            cards.get(index).layout(layout -> LDLib2ScreenUI.absolute(
                    layout, 0, y, imageWidth - 36, CARD_HEIGHT));
        }
    }

    private void addLabel(UIElement parent, Component text, int x, int y, int width) {
        Label label = new Label();
        label.setText(text);
        label.layout(layout -> LDLib2ScreenUI.absolute(layout, x, y, width, 12));
        label.textStyle(style -> style
                .textColor(LDLib2ScreenUI.TEXT_COLOR)
                .fontSize(9)
                .textShadow(true));
        label.setAllowHitTest(false);
        parent.addChild(label);
    }

    private UIElement addSlotBackground(UIElement parent, int x, int y) {
        addPanel(parent, x, y, 18, 18, 0xFF1B1815);
        return addPanel(parent, x + 1, y + 1, 16, 16, 0xFF51473D);
    }

    private UIElement addPanel(UIElement parent, int x, int y, int width, int height, int color) {
        return LDLib2ScreenUI.panel(parent, x, y, width, height, color);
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
        int listX = leftPos + 12;
        int listY = topPos + 32;
        int cardWidth = imageWidth - 36;
        for (int index = 0; index < menu.tradeCount(); index++) {
            int cardY = listY + index * (CARD_HEIGHT + CARD_GAP) - listScroll;
            if (mouseY < listY || mouseY >= listY + imageHeight - 82) {
                return ItemStack.EMPTY;
            }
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
    public boolean mouseScrolled(
            double mouseX, double mouseY, double horizontalScroll, double verticalScroll) {
        int listX = leftPos + 12;
        int listY = topPos + 32;
        int listWidth = imageWidth - 24;
        int listHeight = imageHeight - 82;
        if (tradeList != null && mouseX >= listX && mouseX < listX + listWidth
                && mouseY >= listY && mouseY < listY + listHeight) {
            int contentHeight = cards.size() * (CARD_HEIGHT + CARD_GAP) - CARD_GAP;
            int maximumScroll = Math.max(0, contentHeight - listHeight);
            listScroll = Math.max(0, Math.min(
                    maximumScroll,
                    listScroll - (int) Math.signum(verticalScroll) * (CARD_HEIGHT + CARD_GAP)));
            updateCardPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalScroll, verticalScroll);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int maxMotivation = Math.max(1, menu.maxMotivation());
        int motivationWidth = Math.min(
                MOTIVATION_BAR_WIDTH,
                Math.max(0, menu.motivation() * MOTIVATION_BAR_WIDTH / maxMotivation));
        motivationFill.layout(layout -> layout.width(motivationWidth));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public void removed() {
        disposeUI();
        super.removed();
    }

    private void disposeUI() {
        if (modularUI != null) {
            modularUI.onRemoved();
            modularUI = null;
        }
    }
}
