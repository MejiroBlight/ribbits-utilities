package mejiroblight.ribbits_utilities.fishingpond

import mejiroblight.ribbits_utilities.RibbitsUtilities
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.HolderLookup
import net.minecraft.core.NonNullList
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.ItemTags
import net.minecraft.world.Container
import net.minecraft.world.ContainerHelper
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.BuiltInLootTables
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.Vec3
import java.util.UUID

class FishingPondMarkerBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(RibbitsUtilities.FISHING_POND_MARKER.get(), pos, state), WorldlyContainer {
    private var anchor: BlockPos? = null
    private var rotation = 0
    private var originalTradeBoxState: BlockState? = null
    private var originalTradeBoxData: CompoundTag? = null
    private var pondRibbitUuid: UUID? = null
    private val items: NonNullList<ItemStack> = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY)
    private var selectedTrade: FishingPondTrade? = null
    private var progress = 0
    private var durationTicks = 0
    private var fishingProgress = 0
    private var junkHopperOutputEnabled = false
    private val activationItems = ArrayList<ItemStack>()

    private val progressData = object : ContainerData {
        override fun get(index: Int): Int = when (index) {
            0 -> progress
            1 -> durationTicks
            2 -> if (junkHopperOutputEnabled) 1 else 0
            else -> 0
        }

        override fun set(index: Int, value: Int) {
            when (index) {
                0 -> progress = value
                1 -> durationTicks = value.coerceIn(0, Short.MAX_VALUE.toInt())
                2 -> junkHopperOutputEnabled = value != 0
            }
        }

        override fun getCount(): Int = 3
    }

    fun configure(
        anchor: BlockPos,
        rotation: Int,
        originalTradeBoxState: BlockState,
        originalTradeBoxData: CompoundTag
    ) {
        this.anchor = anchor.immutable()
        this.rotation = rotation
        this.originalTradeBoxState = originalTradeBoxState
        this.originalTradeBoxData = originalTradeBoxData.copy()
        setChanged()
    }

    fun matchesStructure(anchor: BlockPos, rotation: Int): Boolean =
        this.anchor != null && this.anchor == anchor && this.rotation == rotation &&
            pondRibbitUuid != null && originalTradeBoxState != null && originalTradeBoxData != null

    fun originalTradeBoxState(): BlockState? = originalTradeBoxState

    fun originalTradeBoxData(): CompoundTag? = originalTradeBoxData?.copy()

    fun setActivationItems(stacks: List<ItemStack>) {
        activationItems.clear()
        stacks.filterNot(ItemStack::isEmpty).forEach { activationItems.add(it.copy()) }
        setChanged()
    }

    fun activationItems(): List<ItemStack> = activationItems.map(ItemStack::copy)

    fun setPondRibbitUuid(pondRibbitUuid: UUID) {
        this.pondRibbitUuid = pondRibbitUuid
        setChanged()
    }

    fun pondRibbitUuid(): UUID? = pondRibbitUuid

    fun selectedTrade(): FishingPondTrade? = selectedTrade

    fun progress(): Int = progress

    fun progressData(): ContainerData = progressData

    fun requiredCount(slot: Int): Int {
        val requirements = selectedTrade?.requirements() ?: return 0
        return requirements.getOrNull(slot)?.count() ?: 0
    }

    fun isProcessing(): Boolean = progress > 0

    fun junkHopperOutputEnabled(): Boolean = junkHopperOutputEnabled

    fun setJunkHopperOutputEnabled(enabled: Boolean) {
        if (junkHopperOutputEnabled == enabled) return
        junkHopperOutputEnabled = enabled
        setChanged()
    }

    fun selectTrade(trade: FishingPondTrade) {
        if (selectedTrade?.id() == trade.id()) return
        dropInputs()
        selectedTrade = trade
        durationTicks = trade.durationTicks()
        progress = 0
        markInventoryChanged()
    }

    fun clearTrade() {
        if (selectedTrade == null) return
        dropInputs()
        selectedTrade = null
        durationTicks = 0
        progress = 0
        markInventoryChanged()
    }

    fun dropAllContents() {
        val currentLevel = level
        if (currentLevel != null && !currentLevel.isClientSide) {
            for (slot in items.indices) {
                Block.popResource(currentLevel, blockPos, items[slot])
                items[slot] = ItemStack.EMPTY
            }
        }
        progress = 0
        fishingProgress = 0
        markInventoryChanged()
    }

    override fun getContainerSize(): Int = CONTAINER_SIZE

    override fun isEmpty(): Boolean = items.all(ItemStack::isEmpty)

    override fun getItem(slot: Int): ItemStack =
        if (slot in 0 until CONTAINER_SIZE) items[slot] else ItemStack.EMPTY

    override fun removeItem(slot: Int, count: Int): ItemStack {
        if (slot !in 0 until CONTAINER_SIZE || (slot < INPUT_SLOT_COUNT && isProcessing())) {
            return ItemStack.EMPTY
        }
        val removed = ContainerHelper.removeItem(items, slot, count)
        if (!removed.isEmpty) markInventoryChanged()
        return removed
    }

    override fun removeItemNoUpdate(slot: Int): ItemStack {
        if (slot !in 0 until CONTAINER_SIZE || (slot < INPUT_SLOT_COUNT && isProcessing())) {
            return ItemStack.EMPTY
        }
        val removed = ContainerHelper.takeItem(items, slot)
        if (!removed.isEmpty) markInventoryChanged()
        return removed
    }

    override fun setItem(slot: Int, stack: ItemStack) {
        if (slot !in 0 until CONTAINER_SIZE) return
        if (level != null && level!!.isClientSide) {
            items[slot] = stack
            return
        }
        if (slot >= INPUT_SLOT_COUNT || (!stack.isEmpty && !matchesTradeInput(slot, stack))) return
        items[slot] = if (stack.isEmpty) stack else stack.copyWithCount(
            minOf(stack.count, stack.maxStackSize)
        )
        markInventoryChanged()
    }

    override fun stillValid(player: Player): Boolean = Container.stillValidBlockEntity(this, player)

    override fun canPlaceItem(slot: Int, stack: ItemStack): Boolean =
        !isProcessing() && matchesTradeInput(slot, stack)

    private fun matchesTradeInput(slot: Int, stack: ItemStack): Boolean {
        val requirements = selectedTrade?.requirements() ?: return false
        if (stack.isEmpty || slot !in requirements.indices) return false
        return ItemStack.isSameItemSameComponents(requirements[slot].item(), stack)
    }

    override fun clearContent() {
        if (isProcessing()) return
        items.indices.forEach { items[it] = ItemStack.EMPTY }
        markInventoryChanged()
    }

    override fun getSlotsForFace(side: Direction): IntArray =
        if (side != Direction.DOWN) INPUT_SLOTS
        else if (junkHopperOutputEnabled) OUTPUT_AND_JUNK_SLOTS else OUTPUT_SLOTS

    override fun canPlaceItemThroughFace(slot: Int, stack: ItemStack, side: Direction?): Boolean =
        side != Direction.DOWN && matchesTradeInput(slot, stack)

    override fun canTakeItemThroughFace(slot: Int, stack: ItemStack, side: Direction): Boolean =
        side == Direction.DOWN &&
            (slot == OUTPUT_SLOT ||
                (junkHopperOutputEnabled && slot in JUNK_SLOT_START until CONTAINER_SIZE))

    private fun advanceFishing(serverLevel: ServerLevel) {
        fishingProgress++
        if (fishingProgress >= RibbitsUtilitiesGameplayConfig.fishingIntervalTicks()) {
            fishingProgress = 0
            rollFishingLoot(serverLevel)
        }
        setChanged()
    }

    private fun rollFishingLoot(serverLevel: ServerLevel) {
        val anchor = anchor ?: return
        val waterPos = FishingPondStructure.getWaterPosition(anchor, rotation, serverLevel.random.nextInt(3))
        val origin = Vec3.atCenterOf(waterPos)
        val fishingHook = FishingHook(EntityType.FISHING_BOBBER, serverLevel)
        fishingHook.setPos(origin)

        val lootParams = LootParams.Builder(serverLevel)
            .withParameter(LootContextParams.ORIGIN, origin)
            .withParameter(LootContextParams.THIS_ENTITY, fishingHook)
            .withParameter(LootContextParams.TOOL, ItemStack(Items.FISHING_ROD))
            .withLuck(0.0f)
        val ribbit = pondRibbitUuid?.let(serverLevel::getEntity) as? FishingPondRibbitEntity
        if (ribbit != null) lootParams.withParameter(LootContextParams.ATTACKING_ENTITY, ribbit)

        val lootTable = serverLevel.server.reloadableRegistries().getLootTable(BuiltInLootTables.FISHING)
        lootTable.getRandomItems(lootParams.create(LootContextParamSets.FISHING)).forEach { caught ->
            if (!caught.isEmpty && !caught.`is`(ItemTags.FISHES)) addJunkItem(caught)
        }
        setChanged()
    }

    private fun addJunkItem(caught: ItemStack) {
        val remaining = caught.copy()
        for (slot in JUNK_SLOT_START until CONTAINER_SIZE) {
            if (remaining.isEmpty) break
            val stored = items[slot]
            if (
                stored.isEmpty ||
                !ItemStack.isSameItemSameComponents(stored, remaining) ||
                stored.count >= stored.maxStackSize
            ) continue
            val moved = minOf(remaining.count, stored.maxStackSize - stored.count)
            stored.grow(moved)
            remaining.shrink(moved)
        }
        for (slot in JUNK_SLOT_START until CONTAINER_SIZE) {
            if (remaining.isEmpty) break
            if (!items[slot].isEmpty) continue
            val moved = minOf(remaining.count, remaining.maxStackSize)
            items[slot] = remaining.copyWithCount(moved)
            remaining.shrink(moved)
        }
        val currentLevel = level
        if (!remaining.isEmpty && currentLevel != null) Block.popResource(currentLevel, blockPos, remaining)
        markInventoryChanged()
    }

    private fun spawnProcessingParticles(serverLevel: ServerLevel) {
        val anchor = anchor ?: return
        val waterPos = FishingPondStructure.getWaterPosition(anchor, rotation, serverLevel.random.nextInt(3))
        val x = waterPos.x + 0.5
        val surfaceY = waterPos.y + 1.0
        val z = waterPos.z + 0.5
        serverLevel.sendParticles(ParticleTypes.BUBBLE, x, surfaceY - 0.18, z, 2, 0.08, 0.04, 0.08, 0.01)
        serverLevel.sendParticles(ParticleTypes.SPLASH, x, surfaceY, z, 4, 0.12, 0.02, 0.12, 0.02)
    }

    private fun hasCompleteInputs(): Boolean {
        val requirements = selectedTrade?.requirements() ?: return false
        requirements.forEachIndexed { slot, requirement ->
            val input = items[slot]
            if (!ItemStack.isSameItemSameComponents(requirement.item(), input) ||
                input.count < requirement.count()
            ) return false
        }
        for (slot in requirements.size until INPUT_SLOT_COUNT) {
            if (!items[slot].isEmpty) return false
        }
        return true
    }

    private fun canAcceptNextResult(): Boolean {
        val result = selectedTrade?.result() ?: return false
        val output = items[OUTPUT_SLOT]
        if (output.isEmpty) return true
        return ItemStack.isSameItemSameComponents(output, result) &&
            output.count.toLong() + result.count <= minOf(output.maxStackSize, result.maxStackSize)
    }

    private fun dropInputs() {
        val currentLevel = level
        if (currentLevel != null && !currentLevel.isClientSide) {
            for (slot in 0 until INPUT_SLOT_COUNT) {
                Block.popResource(currentLevel, blockPos, items[slot])
                items[slot] = ItemStack.EMPTY
            }
        }
        progress = 0
    }

    private fun markInventoryChanged() {
        setChanged()
        val currentLevel = level
        if (currentLevel != null && !currentLevel.isClientSide) {
            val currentState = blockState ?: return
            currentLevel.sendBlockUpdated(blockPos, currentState, currentState, Block.UPDATE_CLIENTS)
        }
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        val anchor = anchor
        val originalState = originalTradeBoxState
        val originalData = originalTradeBoxData
        if (anchor != null && originalState != null && originalData != null) {
            tag.put("anchor", NbtUtils.writeBlockPos(anchor))
            tag.putInt("rotation", rotation)
            tag.put("original_trade_box_state", NbtUtils.writeBlockState(originalState))
            tag.put("original_trade_box_data", originalData.copy())
            pondRibbitUuid?.let { tag.putUUID("pond_ribbit_uuid", it) }
        }

        val savedItems = ListTag()
        items.forEachIndexed { slot, stack ->
            if (!stack.isEmpty) {
                val savedStack = CompoundTag()
                savedStack.putByte("slot", slot.toByte())
                savedStack.put("stack", stack.save(registries))
                savedItems.add(savedStack)
            }
        }
        tag.put("items", savedItems)
        selectedTrade?.let { tag.put("selected_trade", it.save(registries)) }
        tag.putInt("progress", progress)
        tag.putInt("fishing_progress", fishingProgress)
        tag.putBoolean("junk_hopper_output_enabled", junkHopperOutputEnabled)
        pondRibbitUuid?.let { tag.putUUID("pond_ribbit_uuid", it) }
        val savedActivationItems = ListTag()
        activationItems.forEach { savedActivationItems.add(it.save(registries)) }
        tag.put("activation_items", savedActivationItems)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null)
        rotation = tag.getInt("rotation")
        if (tag.contains("original_trade_box_state")) {
            val blocks = registries.lookupOrThrow(Registries.BLOCK)
            originalTradeBoxState =
                NbtUtils.readBlockState(blocks, tag.getCompound("original_trade_box_state"))
        }
        if (tag.contains("original_trade_box_data")) {
            originalTradeBoxData = tag.getCompound("original_trade_box_data").copy()
        }
        if (tag.hasUUID("pond_ribbit_uuid")) pondRibbitUuid = tag.getUUID("pond_ribbit_uuid")

        items.indices.forEach { items[it] = ItemStack.EMPTY }
        val savedItems = tag.getList("items", CompoundTag.TAG_COMPOUND.toInt())
        for (index in 0 until savedItems.size) {
            val savedStack = savedItems.getCompound(index)
            val slot = savedStack.getByte("slot").toInt()
            if (slot in items.indices) {
                var stack = ItemStack.parse(registries, savedStack.getCompound("stack")).orElse(ItemStack.EMPTY)
                if (slot == OUTPUT_SLOT && !stack.isEmpty && stack.count > stack.maxStackSize) {
                    stack = stack.copyWithCount(stack.maxStackSize)
                }
                items[slot] = stack
            }
        }
        activationItems.clear()
        val savedActivationItems = tag.getList("activation_items", CompoundTag.TAG_COMPOUND.toInt())
        for (index in 0 until savedActivationItems.size) {
            val stack = ItemStack.parse(registries, savedActivationItems.getCompound(index)).orElse(ItemStack.EMPTY)
            if (!stack.isEmpty) activationItems.add(stack)
        }
        selectedTrade = if (tag.contains("selected_trade", CompoundTag.TAG_COMPOUND.toInt())) {
            FishingPondTrade.load(tag.getCompound("selected_trade"), registries).orElse(null)
        } else null
        durationTicks = selectedTrade?.durationTicks() ?: 0
        progress = if (selectedTrade == null) 0 else tag.getInt("progress").coerceIn(0, durationTicks)
        val fishingInterval = RibbitsUtilitiesGameplayConfig.fishingIntervalTicks()
        fishingProgress = tag.getInt("fishing_progress").coerceIn(0, fishingInterval - 1)
        junkHopperOutputEnabled = tag.getBoolean("junk_hopper_output_enabled")
    }

    companion object {
        private const val INPUT_SLOT_COUNT = FishingPondTrade.MAX_INGREDIENTS
        private const val OUTPUT_SLOT = INPUT_SLOT_COUNT
        private const val TRADE_SLOT_COUNT = INPUT_SLOT_COUNT + 1
        private const val JUNK_SLOT_START = TRADE_SLOT_COUNT
        private const val JUNK_SLOT_COUNT = 27
        private const val CONTAINER_SIZE = JUNK_SLOT_START + JUNK_SLOT_COUNT
        private val INPUT_SLOTS = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8)
        private val OUTPUT_SLOTS = intArrayOf(OUTPUT_SLOT)
        private val OUTPUT_AND_JUNK_SLOTS = IntArray(JUNK_SLOT_COUNT + 1) { index ->
            if (index == 0) OUTPUT_SLOT else JUNK_SLOT_START + index - 1
        }

        @JvmStatic
        fun serverTick(
            level: Level,
            pos: BlockPos,
            state: BlockState,
            blockEntity: FishingPondMarkerBlockEntity
        ) {
            blockEntity.anchor?.let { FishingPondStructure.track(level, it, blockEntity.rotation) }

            val wasProcessing = blockEntity.isProcessing()
            val trade = blockEntity.selectedTrade
            if (trade == null || !blockEntity.canAcceptNextResult() || !blockEntity.hasCompleteInputs()) {
                if (blockEntity.progress != 0) {
                    blockEntity.progress = 0
                    blockEntity.markInventoryChanged()
                }
                if (!wasProcessing && level is ServerLevel) blockEntity.advanceFishing(level)
                return
            }

            blockEntity.progress++
            if (blockEntity.progress >= trade.durationTicks()) {
                trade.requirements().forEachIndexed { slot, requirement ->
                    val input = blockEntity.items[slot]
                    input.shrink(requirement.count())
                    if (input.isEmpty) blockEntity.items[slot] = ItemStack.EMPTY
                }
                val result = trade.result()
                val output = blockEntity.items[OUTPUT_SLOT]
                if (output.isEmpty) blockEntity.items[OUTPUT_SLOT] = result else output.grow(result.count)
                level.playSound(null, pos, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 1.0f, 1.0f)
                blockEntity.progress = 0
                blockEntity.markInventoryChanged()
            } else {
                blockEntity.setChanged()
                if (blockEntity.anchor != null && blockEntity.progress % 10 == 0 && level is ServerLevel) {
                    blockEntity.spawnProcessingParticles(level)
                }
            }
        }
    }
}
