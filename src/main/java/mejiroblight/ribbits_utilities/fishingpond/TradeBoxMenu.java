package mejiroblight.ribbits_utilities.fishingpond;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class TradeBoxMenu extends AbstractContainerMenu {
    private static final int INPUT_SLOT_COUNT = FishingPondTrade.MAX_INGREDIENTS;
    private static final int OUTPUT_SLOT = INPUT_SLOT_COUNT;
    private static final int BLOCK_ENTITY_SLOT_COUNT = OUTPUT_SLOT + 1;
    private static final int JUNK_SLOT_COUNT = 27;

    private final FishingPondMarkerBlockEntity blockEntity;
    private final ContainerData progressData;
    private final FishingPondTrade selectedTrade;
    private final boolean junkTab;

    public TradeBoxMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory,
                getBlockEntity(inventory, buffer.readBlockPos()),
                buffer.readBoolean() ? FishingPondTrade.STREAM_CODEC.decode(buffer) : null,
                buffer.readBoolean());
    }

    public TradeBoxMenu(
            int containerId, Inventory inventory, FishingPondMarkerBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, blockEntity.selectedTrade(), false);
    }

    private TradeBoxMenu(
            int containerId,
            Inventory inventory,
            FishingPondMarkerBlockEntity blockEntity,
            FishingPondTrade selectedTrade,
            boolean junkTab) {
        super(RibbitsUtilities.TRADE_BOX_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.progressData = blockEntity.progressData();
        this.selectedTrade = selectedTrade;
        this.junkTab = junkTab;

        if (junkTab) {
            for (int slot = 0; slot < JUNK_SLOT_COUNT; slot++) {
                int junkSlot = BLOCK_ENTITY_SLOT_COUNT + slot;
                addSlot(new Slot(blockEntity, junkSlot, 8 + slot % 9 * 18, 32 + slot / 9 * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        } else {
            for (int slot = 0; slot < INPUT_SLOT_COUNT; slot++) {
                int inputSlot = slot;
                addSlot(new Slot(blockEntity, inputSlot, 30 + inputSlot % 3 * 18, 27 + inputSlot / 3 * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return blockEntity.canPlaceItem(inputSlot, stack);
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return !blockEntity.isProcessing();
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 64;
                    }
                });
            }

            addSlot(new Slot(blockEntity, OUTPUT_SLOT, 124, 45) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }

        addPlayerInventory(inventory);
        addDataSlots(progressData);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (buttonId == 2) {
            if (!junkTab || !(player instanceof ServerPlayer)) {
                return false;
            }
            blockEntity.setJunkHopperOutputEnabled(!blockEntity.junkHopperOutputEnabled());
            broadcastChanges();
            return true;
        }

        if (buttonId != 0 && buttonId != 1) {
            return false;
        }
        boolean openJunkTab = buttonId == 1;
        if (openJunkTab == junkTab) {
            return true;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }

        serverPlayer.openMenu(
                new SimpleMenuProvider(
                        (containerId, inventory, menuPlayer) ->
                                new TradeBoxMenu(containerId, inventory, blockEntity, selectedTrade, openJunkTab),
                        Component.translatable("gui.ribbits_utilities.trade_box")),
                buffer -> {
                    buffer.writeBlockPos(blockEntity.getBlockPos());
                    buffer.writeBoolean(selectedTrade != null);
                    if (selectedTrade != null) {
                        FishingPondTrade.STREAM_CODEC.encode(buffer, selectedTrade);
                    }
                    buffer.writeBoolean(openJunkTab);
                });
        return true;
    }

    private static FishingPondMarkerBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        if (inventory.player.level().getBlockEntity(pos) instanceof FishingPondMarkerBlockEntity blockEntity) {
            return blockEntity;
        }
        throw new IllegalStateException("TradeBox block entity is missing at " + pos);
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 108 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 166));
        }
    }

    public FishingPondMarkerBlockEntity blockEntity() {
        return blockEntity;
    }

    public FishingPondTrade selectedTrade() {
        return selectedTrade;
    }

    public boolean isJunkTab() {
        return junkTab;
    }

    public boolean junkHopperOutputEnabled() {
        return progressData.get(3) != 0;
    }

    public int progress() {
        return progressData.get(0);
    }

    public int duration() {
        return progressData.get(1);
    }

    public int motivation() {
        return progressData.get(2);
    }

    public int maxMotivation() {
        return progressData.get(4);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(slotIndex);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (junkTab) {
            if (slotIndex >= JUNK_SLOT_COUNT) {
                return ItemStack.EMPTY;
            }
            moved = moveItemStackTo(stack, JUNK_SLOT_COUNT, slots.size(), true);
        } else if (slotIndex == OUTPUT_SLOT) {
            moved = moveItemStackTo(stack, BLOCK_ENTITY_SLOT_COUNT, slots.size(), true);
        } else if (slotIndex < BLOCK_ENTITY_SLOT_COUNT) {
            moved = moveItemStackTo(stack, BLOCK_ENTITY_SLOT_COUNT, slots.size(), false);
        } else {
            moved = moveItemStackTo(stack, 0, INPUT_SLOT_COUNT, false);
        }

        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(blockEntity, player);
    }
}
