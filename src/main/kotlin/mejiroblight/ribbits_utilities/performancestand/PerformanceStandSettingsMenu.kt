package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.item.ItemStack

class PerformanceStandSettingsMenu(
    containerId: Int,
    inventory: Inventory,
    private val stand: PerformanceStandBlockEntity
) : AbstractContainerMenu(RibbitsUtilities.PERFORMANCE_STAND_SETTINGS_MENU.get(), containerId) {
    private val synchronizedValues = IntArray(5)
    private val receivedSettings = BooleanArray(synchronizedValues.size)
    private var settingsSynchronized = false
    private val settings = object : ContainerData {
        override fun get(index: Int): Int {
            val level = stand.level
            return if (level == null || level.isClientSide) synchronizedValues[index] else stand.settingsValue(index)
        }

        override fun set(index: Int, value: Int) {
            if (index in synchronizedValues.indices) {
                synchronizedValues[index] = value
                receivedSettings[index] = true
                settingsSynchronized = receivedSettings.all { it }
            }
        }

        override fun getCount(): Int = synchronizedValues.size
    }

    constructor(containerId: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf) :
        this(containerId, inventory, getBlockEntity(inventory, buffer.readBlockPos()))

    init {
        addDataSlots(settings)
    }

    override fun clickMenuButton(player: Player, buttonId: Int): Boolean {
        stand.changeSetting(buttonId)
        broadcastChanges()
        return true
    }

    fun value(index: Int): Int = settings.get(index)

    fun isSettingsSynchronized(): Boolean = settingsSynchronized

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack = ItemStack.EMPTY

    override fun stillValid(player: Player): Boolean = Container.stillValidBlockEntity(stand, player)

    companion object {
        private fun getBlockEntity(inventory: Inventory, pos: BlockPos): PerformanceStandBlockEntity =
            inventory.player.level().getBlockEntity(pos) as? PerformanceStandBlockEntity
                ?: throw IllegalStateException("Performance stand block entity is missing at $pos")
    }
}
