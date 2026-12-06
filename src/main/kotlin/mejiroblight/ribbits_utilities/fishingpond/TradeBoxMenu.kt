package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.mejiro_core.ui.UiSlotMenu
import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.world.Container
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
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
    private var junkTab: Boolean
) : UiSlotMenu(RibbitsUtilities.TRADE_BOX_MENU.get(), containerId) {
    private val progressData: ContainerData = blockEntity.progressData()
    private val menuData = object : ContainerData {
        override fun get(index: Int): Int =
            if (index == TAB_DATA_INDEX) {
                if (junkTab) 1 else 0
            } else {
                progressData.get(index)
            }

        override fun set(index: Int, value: Int) {
            if (index == TAB_DATA_INDEX) {
                junkTab = value != 0
            } else {
                progressData.set(index, value)
            }
        }

        override fun getCount(): Int = progressData.count + 1
    }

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
        for (slot in 0 until INPUT_SLOT_COUNT) {
            val inputSlot = slot
            addUiSlot(tradeInputSlotId(inputSlot), object : Slot(blockEntity, inputSlot, 0, 0) {
                override fun isActive(): Boolean = !junkTab
                override fun mayPlace(stack: ItemStack): Boolean =
                    !junkTab && blockEntity.canPlaceItem(inputSlot, stack)
                override fun mayPickup(player: Player): Boolean =
                    !junkTab
                override fun getMaxStackSize(): Int = 64
            })
        }
        addUiSlot(TRADE_OUTPUT_SLOT_ID, object : Slot(blockEntity, OUTPUT_SLOT, 0, 0) {
            override fun isActive(): Boolean = !junkTab
            override fun mayPlace(stack: ItemStack): Boolean = false
        })
        for (slot in 0 until JUNK_SLOT_COUNT) {
            val junkSlot = BLOCK_ENTITY_SLOT_COUNT + slot
            addUiSlot(junkSlotId(slot), object : Slot(blockEntity, junkSlot, 0, 0) {
                override fun isActive(): Boolean = junkTab
                override fun mayPlace(stack: ItemStack): Boolean = false
            })
        }
        addPlayerInventorySlots(inventory)
        addDataSlots(menuData)
    }

    override fun clickMenuButton(player: Player, buttonId: Int): Boolean {
        if (buttonId == HOPPER_BUTTON_ID) {
            if (!junkTab || player !is ServerPlayer) return false
            blockEntity.setJunkHopperOutputEnabled(!blockEntity.junkHopperOutputEnabled())
            broadcastChanges()
            return true
        }
        if (buttonId != TRADE_TAB_BUTTON_ID && buttonId != JUNK_TAB_BUTTON_ID) return false
        if (player !is ServerPlayer) return false
        junkTab = buttonId == JUNK_TAB_BUTTON_ID
        broadcastChanges()
        return true
    }

    fun blockEntity(): FishingPondMarkerBlockEntity = blockEntity
    fun selectedTrade(): FishingPondTrade? = selectedTrade
    fun isJunkTab(): Boolean = junkTab
    fun junkHopperOutputEnabled(): Boolean = progressData.get(2) != 0
    fun progress(): Int = progressData.get(0)
    fun duration(): Int = progressData.get(1)

    private fun addPlayerInventorySlots(inventory: Inventory) {
        for (row in 0 until 3) {
            for (column in 0 until 9) {
                val slotIndex = column + row * 9 + 9
                addUiSlot(
                    playerInventorySlotId(row, column),
                    Slot(inventory, slotIndex, 0, 0)
                )
            }
        }
        for (column in 0 until 9) {
            addUiSlot(
                playerHotbarSlotId(column),
                Slot(inventory, column, 0, 0)
            )
        }
    }

    companion object {
        const val TRADE_OUTPUT_SLOT_ID = "trade.output"
        const val TRADE_TAB_BUTTON_ID = 0
        const val JUNK_TAB_BUTTON_ID = 1
        const val HOPPER_BUTTON_ID = 2
        private const val INPUT_SLOT_COUNT = FishingPondTrade.MAX_INGREDIENTS
        private const val OUTPUT_SLOT = INPUT_SLOT_COUNT
        private const val BLOCK_ENTITY_SLOT_COUNT = OUTPUT_SLOT + 1
        private const val JUNK_SLOT_COUNT = 27
        private const val PLAYER_SLOT_START = BLOCK_ENTITY_SLOT_COUNT + JUNK_SLOT_COUNT
        private const val TAB_DATA_INDEX = 3

        fun tradeInputSlotId(index: Int): String = "trade.input.$index"

        fun junkSlotId(index: Int): String = "junk.$index"

        fun playerInventorySlotId(row: Int, column: Int): String = "player.inventory.$row.$column"

        fun playerHotbarSlotId(column: Int): String = "player.hotbar.$column"

        private fun getBlockEntity(inventory: Inventory, pos: BlockPos): FishingPondMarkerBlockEntity =
            inventory.player.level().getBlockEntity(pos) as? FishingPondMarkerBlockEntity
                ?: throw IllegalStateException("TradeBox block entity is missing at $pos")
    }

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack {
        if (slotIndex !in slots.indices) return ItemStack.EMPTY
        val slot = slots[slotIndex]
        if (!slot.hasItem()) return ItemStack.EMPTY
        if (junkTab) {
            if (slotIndex !in BLOCK_ENTITY_SLOT_COUNT until PLAYER_SLOT_START) {
                return ItemStack.EMPTY
            }
        } else if (slotIndex !in 0 until BLOCK_ENTITY_SLOT_COUNT &&
            slotIndex !in PLAYER_SLOT_START until slots.size
        ) {
            return ItemStack.EMPTY
        }
        val stack = slot.item
        val original = stack.copy()
        val moved = if (junkTab) {
            moveItemStackTo(stack, PLAYER_SLOT_START, slots.size, true)
        } else if (slotIndex == OUTPUT_SLOT) {
            moveItemStackTo(stack, PLAYER_SLOT_START, slots.size, true)
        } else if (slotIndex < BLOCK_ENTITY_SLOT_COUNT) {
            moveItemStackTo(stack, PLAYER_SLOT_START, slots.size, false)
        } else {
            moveItemStackTo(stack, 0, INPUT_SLOT_COUNT, false)
        }
        if (!moved) return ItemStack.EMPTY
        if (stack.isEmpty) slot.set(ItemStack.EMPTY) else slot.setChanged()
        slot.onTake(player, stack)
        return original
    }

    override fun stillValid(player: Player): Boolean = Container.stillValidBlockEntity(blockEntity, player)
}
