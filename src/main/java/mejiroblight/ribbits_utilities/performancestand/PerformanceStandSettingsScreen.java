package mejiroblight.ribbits_utilities.performancestand;

import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;

import mejiroblight.ribbits_utilities.client.LDLib2ScreenUI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

public class PerformanceStandSettingsScreen extends AbstractContainerScreen<PerformanceStandSettingsMenu> {
    private ModularUI modularUI;
    private UIElement motivationFill;
    private Label statusLabel;
    private Label monitoredLabel;
    private Label positionLabel;
    private Label motivationLabel;
    private Label volumeLabel;
    private Label loopsLabel;
    private Label scheduleLabel;
    private Label timeLabel;
    private Button scheduleButton;
    private Label ambientVolumeLabel;
    private Label pondInstrumentLabel;
    private Label performerInstrumentLabel;

    public PerformanceStandSettingsScreen(
            PerformanceStandSettingsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 280;
        inventoryLabelY = imageHeight + 20;
    }

    @Override
    protected void init() {
        disposeUI();
        super.init();

        UIElement root = LDLib2ScreenUI.root(this);
        addPanel(root, leftPos, topPos, imageWidth, imageHeight, 0xFF171411);
        addPanel(root, leftPos + 1, topPos + 1, imageWidth - 2, imageHeight - 2, 0xFF40362D);
        addPanel(root, leftPos + 2, topPos + 2, imageWidth - 4, 14, 0xFF28231E);
        LDLib2ScreenUI.label(root, title, leftPos + 8, topPos + 6, 200);
        statusLabel = addLabel(root, Component.empty(), 8, 25, 180);
        monitoredLabel = addLabel(root, Component.empty(), 8, 43, 180);
        positionLabel = addLabel(root, Component.empty(), 8, 64, 180);
        motivationLabel = addLabel(root, Component.empty(), 8, 74, 180);
        volumeLabel = addLabel(root, Component.empty(), 8, 105, 180);
        loopsLabel = addLabel(root, Component.empty(), 8, 130, 180);
        scheduleLabel = addLabel(root, Component.empty(), 8, 155, 180);
        timeLabel = addLabel(root, Component.empty(), 8, 180, 180);
        ambientVolumeLabel = addLabel(root, Component.empty(), 8, 205, 180);
        pondInstrumentLabel = addLabel(root, Component.empty(), 8, 230, 180);
        performerInstrumentLabel = addLabel(root, Component.empty(), 8, 255, 180);
        addPanel(root, leftPos + 9, topPos + 84, 100, 6, 0xFF5A5146);
        motivationFill = addPanel(root, leftPos + 9, topPos + 84, 0, 6, 0xFFD5A64E);
        addActionButton(root, 0, "<", 208, 43, 18, 18);
        addActionButton(root, 1, ">", 228, 43, 18, 18);
        addActionButton(root, 2, "-", 190, 101, 22, 18);
        addActionButton(root, 3, "+", 218, 101, 22, 18);
        addActionButton(root, 4, "-", 190, 126, 22, 18);
        addActionButton(root, 5, "+", 218, 126, 22, 18);
        scheduleButton = addActionButton(root, 6, "", 182, 151, 64, 18);
        addActionButton(root, 7, "-6m", 186, 176, 30, 18);
        addActionButton(root, 8, "+6m", 216, 176, 30, 18);
        addActionButton(root, 9, "-", 190, 201, 22, 18);
        addActionButton(root, 10, "+", 218, 201, 22, 18);
        addActionButton(root, 11, "<", 190, 226, 22, 18);
        addActionButton(root, 12, ">", 218, 226, 22, 18);
        addActionButton(root, 13, "<", 190, 251, 22, 18);
        addActionButton(root, 14, ">", 218, 251, 22, 18);

        modularUI = ModularUI.of(UI.of(root));
        modularUI.setScreenAndInit(this);
        addRenderableWidget(modularUI.getWidget());
    }

    private Component scheduleButtonText() {
        return Component.translatable(menu.value(8) == 1
                ? "gui.ribbits_utilities.performance_stand.schedule_on"
                : "gui.ribbits_utilities.performance_stand.schedule_off");
    }

    private Component instrumentName(int selection) {
        return Component.translatable(switch (selection) {
            case 1 -> "gui.ribbits_utilities.performance_stand.instrument.bass";
            case 2 -> "gui.ribbits_utilities.performance_stand.instrument.bongo";
            case 3 -> "gui.ribbits_utilities.performance_stand.instrument.flute";
            case 4 -> "gui.ribbits_utilities.performance_stand.instrument.guitar";
            default -> "gui.ribbits_utilities.performance_stand.instrument.random";
        });
    }

    @Override
    public void removed() {
        disposeUI();
        super.removed();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int pondCount = menu.value(0);
        int motivation = menu.value(5);
        int maxMotivation = Math.max(1, menu.value(15));
        int hour = (menu.value(9) / 1000 + 6) % 24;
        int minute = menu.value(9) % 1000 * 60 / 1000;
        String position = pondCount == 0
                ? Component.translatable("gui.ribbits_utilities.performance_stand.no_ponds").getString()
                : Component.translatable("gui.ribbits_utilities.performance_stand.position",
                        menu.value(2), menu.value(3), menu.value(4)).getString();
        String status = Component.translatable(menu.value(10) == 1
                ? "gui.ribbits_utilities.performance_stand.fueled"
                : "gui.ribbits_utilities.performance_stand.no_fuel").getString();
        if (menu.value(11) == 1) {
            status += "  " + Component.translatable(
                    "gui.ribbits_utilities.performance_stand.playing").getString();
        }

        statusLabel.setText(Component.translatable("gui.ribbits_utilities.performance_stand.status", status));
        monitoredLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.monitored",
                pondCount == 0 ? 0 : menu.value(1) + 1, pondCount));
        positionLabel.setText(Component.literal(position));
        motivationLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.motivation", motivation, maxMotivation));
        volumeLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.volume", menu.value(6)));
        loopsLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.loops", menu.value(7)));
        scheduleLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.schedule"));
        timeLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.time", hour, minute));
        ambientVolumeLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.ambient_volume", menu.value(12)));
        pondInstrumentLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.pond_instrument",
                instrumentName(menu.value(13))));
        performerInstrumentLabel.setText(Component.translatable(
                "gui.ribbits_utilities.performance_stand.performer_instrument",
                instrumentName(menu.value(14))));
        scheduleButton.setText(scheduleButtonText());
        int width = Math.min(100, Math.max(0, motivation * 100 / maxMotivation));
        motivationFill.layout(layout -> layout.width(width));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    private Label addLabel(UIElement root, Component text, int x, int y, int width) {
        Label label = new Label();
        label.setText(text);
        label.layout(layout -> LDLib2ScreenUI.absolute(layout, leftPos + x, topPos + y, width, 12));
        label.textStyle(style -> style
                .textColor(LDLib2ScreenUI.TEXT_COLOR)
                .fontSize(9)
                .textShadow(true));
        label.setAllowHitTest(false);
        root.addChild(label);
        return label;
    }

    private Button addActionButton(
            UIElement root, int action, String labelText, int x, int y, int width, int height) {
        return LDLib2ScreenUI.button(
                root,
                Component.literal(labelText),
                leftPos + x,
                topPos + y,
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

    private UIElement addPanel(UIElement root, int x, int y, int width, int height, int color) {
        return LDLib2ScreenUI.panel(root, x, y, width, height, color);
    }

    private void disposeUI() {
        if (modularUI != null) {
            modularUI.onRemoved();
            modularUI = null;
        }
    }
}
