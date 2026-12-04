package mejiroblight.ribbits_utilities.performancestand;

import mejiroblight.ribbits_utilities.RibbitsUtilities;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;

public class PerformanceStandSettingsMenu extends AbstractContainerMenu {
    private final PerformanceStandBlockEntity stand;
    private final int[] synchronizedValues = new int[5];
    private final ContainerData settings = new ContainerData() {
        @Override
        public int get(int index) {
            if (stand.getLevel() == null || stand.getLevel().isClientSide) {
                return synchronizedValues[index];
            }
            return stand.settingsValue(index);
        }

        @Override
        public void set(int index, int value) {
            if (index >= 0 && index < synchronizedValues.length) {
                synchronizedValues[index] = value;
            }
        }

        @Override
        public int getCount() {
            return 16;
        }
    };

    public PerformanceStandSettingsMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, getBlockEntity(inventory, buffer.readBlockPos()));
    }

    public PerformanceStandSettingsMenu(
            int containerId, Inventory inventory, PerformanceStandBlockEntity stand) {
        super(RibbitsUtilities.PERFORMANCE_STAND_SETTINGS_MENU.get(), containerId);
        this.stand = stand;
        addDataSlots(settings);
    }

    private static PerformanceStandBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        if (inventory.player.level().getBlockEntity(pos) instanceof PerformanceStandBlockEntity stand) {
            return stand;
        }
        throw new IllegalStateException("Performance stand block entity is missing at " + pos);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        stand.changeSetting(buttonId);
        broadcastChanges();
        return true;
    }

    public int value(int index) {
        return settings.get(index);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(stand, player);
    }
}
