package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.world.Container
import net.minecraft.world.SimpleMenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.network.IContainerFactory
import net.minecraft.server.level.ServerPlayer

class TradeBoxMenu private constructor(
    containerId: Int,
    inventory: Inventory,
    private val blockEntity: FishingPondMarkerBlockEntity,
    private val selectedTrade: FishingPondTrade?,
    private val junkTab: Boolean
) : AbstractContainerMenu(RibbitsUtilities.TRADE_BOX_MENU.get(), containerId) {
    private val progressData: ContainerData = blockEntity.progressData()

    constructor(containerId: Int, inventory: Inventory, buffer: RegistryFriendlyByteBuf) : this(
        containerId,
        inventory,
        getBlockEntity(inventory, buffer.readBlockPos()),
        if (buffer.readBoolean()) FishingPondTrade.STREAM_CODEC.decode(buffer) else null,
        buffer.readBoolean()
    )

    constructor(containerId: Int, inventory: Inventory, blockEntity: FishingPondMarkerBlockEntity) :
        this(containerId, inventory, blockEntity, blockEntity.selectedTrade(), false)

    init {
        if (junkTab) {
            for (slot in 0 until JUNK_SLOT_COUNT) {
                val junkSlot = BLOCK_ENTITY_SLOT_COUNT + slot
                addSlot(object : Slot(blockEntity, junkSlot, 8 + slot % 9 * 18, 32 + slot / 9 * 18) {
                    override fun mayPlace(stack: ItemStack): Boolean = false
                })
            }
        } else {
            for (slot in 0 until INPUT_SLOT_COUNT) {
                val inputSlot = slot
                addSlot(object : Slot(blockEntity, inputSlot, 30 + inputSlot % 3 * 18, 27 + inputSlot / 3 * 18) {
                    override fun mayPlace(stack: ItemStack): Boolean = blockEntity.canPlaceItem(inputSlot, stack)
                    override fun mayPickup(player: Player): Boolean = !blockEntity.isProcessing()
                    override fun getMaxStackSize(): Int = 64
                })
            }
            addSlot(object : Slot(blockEntity, OUTPUT_SLOT, 124, 45) {
                override fun mayPlace(stack: ItemStack): Boolean = false
            })
        }
        addPlayerInventory(inventory)
        addDataSlots(progressData)
    }

    override fun clickMenuButton(player: Player, buttonId: Int): Boolean {
        if (buttonId == 2) {
            if (!junkTab || player !is ServerPlayer) return false
            blockEntity.setJunkHopperOutputEnabled(!blockEntity.junkHopperOutputEnabled())
            broadcastChanges()
            return true
        }
        if (buttonId != 0 && buttonId != 1) return false
        val openJunkTab = buttonId == 1
        if (openJunkTab == junkTab) return true
        if (player !is ServerPlayer) return false
        player.openMenu(
            SimpleMenuProvider(
                { id, inv, _ -> TradeBoxMenu(id, inv, blockEntity, selectedTrade, openJunkTab) },
                Component.translatable("gui.ribbits_utilities.trade_box")
            )
        ) { buffer ->
            buffer.writeBlockPos(blockEntity.blockPos)
            buffer.writeBoolean(selectedTrade != null)
            selectedTrade?.let { FishingPondTrade.STREAM_CODEC.encode(buffer, it) }
            buffer.writeBoolean(openJunkTab)
        }
        return true
    }

    fun blockEntity(): FishingPondMarkerBlockEntity = blockEntity
    fun selectedTrade(): FishingPondTrade? = selectedTrade
    fun isJunkTab(): Boolean = junkTab
    fun junkHopperOutputEnabled(): Boolean = progressData.get(2) != 0
    fun progress(): Int = progressData.get(0)
    fun duration(): Int = progressData.get(1)

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack {
        if (slotIndex !in 0 until slots.size) return ItemStack.EMPTY
        val slot = slots[slotIndex]
        if (!slot.hasItem()) return ItemStack.EMPTY
        val stack = slot.item
        val original = stack.copy()
        val moved = if (junkTab) {
            if (slotIndex >= JUNK_SLOT_COUNT) return ItemStack.EMPTY
            moveItemStackTo(stack, JUNK_SLOT_COUNT, slots.size, true)
        } else if (slotIndex == OUTPUT_SLOT) {
            moveItemStackTo(stack, BLOCK_ENTITY_SLOT_COUNT, slots.size, true)
        } else if (slotIndex < BLOCK_ENTITY_SLOT_COUNT) {
            moveItemStackTo(stack, BLOCK_ENTITY_SLOT_COUNT, slots.size, false)
        } else {
            moveItemStackTo(stack, 0, INPUT_SLOT_COUNT, false)
        }
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.set(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return original
    }

    override fun stillValid(player: Player): Boolean = Container.stillValidBlockEntity(blockEntity, player)

    private fun addPlayerInventory(inventory: Inventory) {
        for (row in 0 until 3) {
            for (column in 0 until 9) {
                addSlot(Slot(inventory, column + row * 9 + 9, 8 + column * 18, 108 + row * 18))
            }
        }
        for (column in 0 until 9) addSlot(Slot(inventory, column, 8 + column * 18, 166))
    }

    companion object {
        private const val INPUT_SLOT_COUNT = FishingPondTrade.MAX_INGREDIENTS
        private const val OUTPUT_SLOT = INPUT_SLOT_COUNT
        private const val BLOCK_ENTITY_SLOT_COUNT = OUTPUT_SLOT + 1
        private const val JUNK_SLOT_COUNT = 27

        private fun getBlockEntity(inventory: Inventory, pos: BlockPos): FishingPondMarkerBlockEntity =
            inventory.player.level().getBlockEntity(pos) as? FishingPondMarkerBlockEntity
                ?: throw IllegalStateException("TradeBox block entity is missing at $pos")
    }
}
