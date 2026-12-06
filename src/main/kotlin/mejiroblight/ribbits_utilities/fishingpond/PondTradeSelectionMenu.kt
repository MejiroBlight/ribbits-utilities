package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.item.ItemStack

class PondTradeSelectionMenu : AbstractContainerMenu {
    private val tradeBoxPos: BlockPos
    private val blockEntity: FishingPondMarkerBlockEntity?
    private val trades: List<FishingPondTrade>
    private val selectedIndex: DataSlot = DataSlot.standalone()
    private var committedSelectedIndex: Int

    constructor(containerId: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf) :
            super(RibbitsUtilities.POND_TRADE_MENU.get(), containerId) {
        tradeBoxPos = buffer.readBlockPos()
        val tradeCount = buffer.readVarInt()
        require(tradeCount in 0..1024) { "Invalid fishing pond trade count: $tradeCount" }
        trades = List(tradeCount) { FishingPondTrade.STREAM_CODEC.decode(buffer) }
        selectedIndex.set(normalizeSelectionIndex(buffer.readVarInt(), trades.size))
        committedSelectedIndex = selectedIndex.get()
        blockEntity = getBlockEntity(inventory, tradeBoxPos)
        addDataSlot(selectedIndex)
    }

    constructor(
        containerId: Int,
        inventory: Inventory,
        blockEntity: FishingPondMarkerBlockEntity,
        trades: List<FishingPondTrade>,
        selectedIndex: Int
    ) : super(RibbitsUtilities.POND_TRADE_MENU.get(), containerId) {
        tradeBoxPos = blockEntity.blockPos
        this.blockEntity = blockEntity
        this.trades = trades.toList()
        this.selectedIndex.set(normalizeSelectionIndex(selectedIndex, trades.size))
        committedSelectedIndex = this.selectedIndex.get()
        addDataSlot(this.selectedIndex)
    }

    fun selectedTrade(): FishingPondTrade? = trades.getOrNull(selectedIndex.get())
    fun selectedIndex(): Int = selectedIndex.get()
    fun committedSelectedIndex(): Int = committedSelectedIndex
    fun tradeCount(): Int = trades.size
    fun trade(index: Int): FishingPondTrade = trades[index]
    fun trades(): List<FishingPondTrade> = trades

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack = ItemStack.EMPTY

    override fun clickMenuButton(player: Player, buttonId: Int): Boolean {
        val blockEntity = blockEntity ?: return false
        if (!blockEntity.stillValid(player)) return false
        if (buttonId >= APPLY_SELECTION_BUTTON_OFFSET) {
            val index = buttonId - APPLY_SELECTION_BUTTON_OFFSET - 1
            if (index >= trades.size) return false
            selectedIndex.set(index)
            return applySelection()
        }
        if (buttonId == APPLY_BUTTON_ID) return applySelection()
        if (buttonId == CANCEL_BUTTON_ID) {
            selectedIndex.set(committedSelectedIndex)
            return true
        }
        val tradeIndex = buttonId - TRADE_BUTTON_OFFSET
        if (tradeIndex < 0 || tradeIndex >= trades.size) return false
        selectedIndex.set(if (selectedIndex.get() == tradeIndex) -1 else tradeIndex)
        return true
    }

    override fun stillValid(player: Player): Boolean {
        val blockEntity = blockEntity ?: return false
        return Container.stillValidBlockEntity(blockEntity, player) && blockEntity.pondRibbitUuid() != null
    }

    private fun applySelection(): Boolean {
        val blockEntity = blockEntity ?: return false
        val index = selectedIndex.get()
        if (index == -1) blockEntity.clearTrade() else blockEntity.selectTrade(trades[index])
        committedSelectedIndex = index
        return true
    }

    companion object {
        const val TRADE_BUTTON_OFFSET = 10
        const val APPLY_BUTTON_ID = 0
        const val CANCEL_BUTTON_ID = 1
        private const val APPLY_SELECTION_BUTTON_OFFSET = 2048

        @JvmStatic
        fun applySelectionButtonId(selectedIndex: Int): Int = APPLY_SELECTION_BUTTON_OFFSET + selectedIndex + 1

        private fun getBlockEntity(inventory: Inventory, pos: BlockPos): FishingPondMarkerBlockEntity? =
            inventory.player.level().getBlockEntity(pos) as? FishingPondMarkerBlockEntity

        private fun normalizeSelectionIndex(index: Int, size: Int): Int =
            if (index < 0 || size == 0) -1 else Math.floorMod(index, size)
    }
}
