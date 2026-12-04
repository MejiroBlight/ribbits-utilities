package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public class PondTradeSelectionMenu extends AbstractContainerMenu {
    public static final int TRADE_BUTTON_OFFSET = 10;
    public static final int APPLY_BUTTON_ID = 0;
    public static final int CANCEL_BUTTON_ID = 1;
    private static final int APPLY_SELECTION_BUTTON_OFFSET = 2048;

    private final BlockPos tradeBoxPos;
    private final FishingPondMarkerBlockEntity blockEntity;
    private final List<FishingPondTrade> trades;
    private final DataSlot selectedIndex = DataSlot.standalone();
    private final ContainerData progressData;
    private int committedSelectedIndex;

    public PondTradeSelectionMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(RibbitsUtilities.POND_TRADE_MENU.get(), containerId);
        tradeBoxPos = buffer.readBlockPos();
        int tradeCount = buffer.readVarInt();
        if (tradeCount < 0 || tradeCount > 1024) {
            throw new IllegalArgumentException("Invalid fishing pond trade count: " + tradeCount);
        }

        List<FishingPondTrade> receivedTrades = new ArrayList<>(tradeCount);
        for (int i = 0; i < tradeCount; i++) {
            receivedTrades.add(FishingPondTrade.STREAM_CODEC.decode(buffer));
        }
        trades = List.copyOf(receivedTrades);
        selectedIndex.set(normalizeSelectionIndex(buffer.readVarInt(), trades.size()));
        committedSelectedIndex = selectedIndex.get();
        blockEntity = getBlockEntity(inventory, tradeBoxPos);
        progressData = blockEntity == null ? new SimpleContainerData(5) : blockEntity.progressData();
        addDataSlot(selectedIndex);
        addDataSlots(progressData);
    }

    public PondTradeSelectionMenu(
            int containerId,
            Inventory inventory,
            FishingPondMarkerBlockEntity blockEntity,
            List<FishingPondTrade> trades,
            int selectedIndex) {
        super(RibbitsUtilities.POND_TRADE_MENU.get(), containerId);
        this.tradeBoxPos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.trades = List.copyOf(trades);
        this.progressData = blockEntity.progressData();
        this.selectedIndex.set(normalizeSelectionIndex(selectedIndex, trades.size()));
        committedSelectedIndex = this.selectedIndex.get();
        addDataSlot(this.selectedIndex);
        addDataSlots(progressData);
    }

    private static FishingPondMarkerBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        return inventory.player.level().getBlockEntity(pos) instanceof FishingPondMarkerBlockEntity blockEntity
                ? blockEntity
                : null;
    }

    public FishingPondTrade selectedTrade() {
        int index = selectedIndex.get();
        return index >= 0 && index < trades.size() ? trades.get(index) : null;
    }

    public int selectedIndex() {
        return selectedIndex.get();
    }

    public int committedSelectedIndex() {
        return committedSelectedIndex;
    }

    public int motivation() {
        return progressData.get(2);
    }

    public int maxMotivation() {
        return progressData.get(4);
    }

    public int tradeCount() {
        return trades.size();
    }

    public static int applySelectionButtonId(int selectedIndex) {
        return APPLY_SELECTION_BUTTON_OFFSET + selectedIndex + 1;
    }

    public FishingPondTrade trade(int index) {
        return trades.get(index);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (blockEntity == null || !blockEntity.stillValid(player)) {
            return false;
        }

        if (buttonId >= APPLY_SELECTION_BUTTON_OFFSET) {
            int index = buttonId - APPLY_SELECTION_BUTTON_OFFSET - 1;
            if (index < -1 || index >= trades.size()) {
                return false;
            }
            selectedIndex.set(index);
            return applySelection();
        }

        if (buttonId == APPLY_BUTTON_ID) {
            return applySelection();
        }

        if (buttonId == CANCEL_BUTTON_ID) {
            selectedIndex.set(committedSelectedIndex);
            return true;
        }

        int tradeIndex = buttonId - TRADE_BUTTON_OFFSET;
        if (tradeIndex < 0 || tradeIndex >= trades.size()) {
            return false;
        }

        selectedIndex.set(selectedIndex.get() == tradeIndex ? -1 : tradeIndex);
        return true;
    }

    private boolean applySelection() {
        int index = selectedIndex.get();
        if (index == -1) {
            blockEntity.clearTrade();
        } else {
            blockEntity.selectTrade(trades.get(index));
        }
        committedSelectedIndex = index;
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity != null
                && Container.stillValidBlockEntity(blockEntity, player)
                && blockEntity.pondRibbitUuid() != null;
    }

    private static int normalizeSelectionIndex(int index, int size) {
        return index < 0 || size == 0 ? -1 : Math.floorMod(index, size);
    }
}
