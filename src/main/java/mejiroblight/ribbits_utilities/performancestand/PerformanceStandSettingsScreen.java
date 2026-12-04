package mejiroblight.ribbits_utilities.performancestand;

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

public class PerformanceStandSettingsScreen extends AbstractContainerScreen<PerformanceStandSettingsMenu> {
    private UiHost ui;

    public PerformanceStandSettingsScreen(
            PerformanceStandSettingsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 228;
        imageHeight = 168;
        inventoryLabelY = imageHeight + 20;
    }

    @Override
    protected void init() {
        super.init();

        BoxNode root = UiComponents.box().style(UiStyle.builder()
                .width(imageWidth)
                .height(imageHeight)
                .backgroundColor(0xFF171411)
                .build());
        CoreScreenUI.panel(root, 1, 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        CoreScreenUI.panel(root, 2, 2, imageWidth - 4, 14, 0xFF28231E);
        CoreScreenUI.label(root, title, 8, 6, 200);
        CoreScreenUI.label(
                root,
                () -> Component.translatable("gui.ribbits_utilities.performance_stand.volume", menu.value(0)),
                8,
                27,
                150);
        CoreScreenUI.label(
                root,
                () -> Component.translatable("gui.ribbits_utilities.performance_stand.loops", menu.value(1)),
                8,
                52,
                150);
        CoreScreenUI.label(
                root,
                () -> Component.translatable("gui.ribbits_utilities.performance_stand.schedule"),
                8,
                77,
                150);
        CoreScreenUI.label(root, this::timeLabel, 8, 102, 150);
        CoreScreenUI.label(
                root,
                () -> Component.translatable(
                        "gui.ribbits_utilities.performance_stand.ambient_volume", menu.value(4)),
                8,
                127,
                150);

        addActionButton(root, 0, "-", 176, 24, 20, 18);
        addActionButton(root, 1, "+", 200, 24, 20, 18);
        addActionButton(root, 2, "-", 176, 49, 20, 18);
        addActionButton(root, 3, "+", 200, 49, 20, 18);
        CoreScreenUI.button(
                root,
                () -> scheduleButtonText(),
                164,
                74,
                56,
                18,
                event -> clickMenuButton(4));
        addActionButton(root, 5, "-6m", 164, 99, 28, 18);
        addActionButton(root, 6, "+6m", 192, 99, 28, 18);
        addActionButton(root, 7, "-", 176, 124, 20, 18);
        addActionButton(root, 8, "+", 200, 124, 20, 18);

        ui = new UiHost(root);
        ui.layout(leftPos, topPos, imageWidth, imageHeight);
    }

    private Component timeLabel() {
        int hour = (menu.value(3) / 1000 + 6) % 24;
        int minute = menu.value(3) % 1000 * 60 / 1000;
        return Component.translatable("gui.ribbits_utilities.performance_stand.time", hour, minute);
    }

    private Component scheduleButtonText() {
        return Component.translatable(menu.value(2) == 1
                ? "gui.ribbits_utilities.performance_stand.schedule_on"
                : "gui.ribbits_utilities.performance_stand.schedule_off");
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ui.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return ui.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    private void addActionButton(
            BoxNode root, int action, String label, int x, int y, int width, int height) {
        CoreScreenUI.button(
                root,
                Component.literal(label),
                x,
                y,
                width,
                height,
                event -> clickMenuButton(action));
    }

    private void clickMenuButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
        }
    }
}
