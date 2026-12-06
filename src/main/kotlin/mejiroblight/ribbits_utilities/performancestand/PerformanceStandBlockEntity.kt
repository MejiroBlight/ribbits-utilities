package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.ribbits_utilities.RibbitsUtilities
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtUtils
import net.minecraft.server.level.ServerLevel
import net.minecraft.nbt.ListTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import java.util.UUID

class PerformanceStandBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(RibbitsUtilities.PERFORMANCE_STAND_BLOCK_ENTITY.get(), pos, state) {
    private var anchor: BlockPos? = null
    private var rotation = 0
    private var originalNoteState: BlockState? = null
    private var originalNoteData: CompoundTag? = null
    private var ribbitUuid: UUID? = null
    private var lastScheduleDay = Long.MIN_VALUE
    private var performanceLoops = DEFAULT_LOOPS
    private var volumePercent = DEFAULT_VOLUME_PERCENT
    private var ambientVolumePercent = DEFAULT_AMBIENT_VOLUME_PERCENT
    private var scheduledTime = DEFAULT_SCHEDULED_TIME
    private var scheduleEnabled = false
    private val activationItems = ArrayList<ItemStack>()

    fun configure(
        anchor: BlockPos,
        rotation: Int,
        originalNoteState: BlockState,
        originalNoteData: CompoundTag?,
        ribbitUuid: UUID
    ) {
        this.anchor = anchor.immutable()
        this.rotation = rotation
        this.originalNoteState = originalNoteState
        this.originalNoteData = originalNoteData?.copy()
        this.ribbitUuid = ribbitUuid
        setChanged()
    }

    fun matchesStructure(anchor: BlockPos, rotation: Int): Boolean =
        this.anchor != null && this.anchor == anchor && this.rotation == rotation &&
            ribbitUuid != null && originalNoteState != null

    fun anchor(): BlockPos? = anchor
    fun rotation(): Int = rotation
    fun ribbitUuid(): UUID? = ribbitUuid
    fun originalNoteState(): BlockState? = originalNoteState
    fun originalNoteData(): CompoundTag? = originalNoteData?.copy()

    fun setActivationItems(stacks: List<ItemStack>) {
        activationItems.clear()
        stacks.filterNot(ItemStack::isEmpty).forEach { activationItems.add(it.copy()) }
        setChanged()
    }

    fun activationItems(): List<ItemStack> = activationItems.map(ItemStack::copy)

    private fun checkScheduledPerformance(serverLevel: ServerLevel) {
        if (!scheduleEnabled) return
        val day = Math.floorDiv(serverLevel.dayTime, 24_000L)
        val time = Math.floorMod(serverLevel.dayTime, 24_000L).toInt()
        if (time == scheduledTime && lastScheduleDay != day) {
            lastScheduleDay = day
            requestPerformance()
            setChanged()
        }
    }

    fun inviteNearbyPonds(serverLevel: ServerLevel) {
        val uuid = ribbitUuid ?: return
        val performer = serverLevel.getEntity(uuid) as? PerformanceStandRibbitEntity ?: return
        performer.inviteNearbyPondRibbits(serverLevel)
    }

    fun requestPerformance(): Boolean {
        val serverLevel = level as? ServerLevel ?: return false
        val uuid = ribbitUuid ?: return false
        val performer = serverLevel.getEntity(uuid) as? PerformanceStandRibbitEntity ?: return false
        if (performer.hasPendingOrPlayingMusic()) return false
        val anchor = anchor ?: return false
        performer.startPerformance(
            performanceLoops,
            volumePercent / 100.0f,
            ambientVolumePercent / 100.0f
        )
        serverLevel.sendParticles(
            ParticleTypes.NOTE,
            anchor.x + 0.5, anchor.y + 1.4, anchor.z + 0.5,
            6, 0.35, 0.2, 0.35, 0.0
        )
        setChanged()
        return true
    }

    fun settingsValue(index: Int): Int = when (index) {
        0 -> volumePercent
        1 -> performanceLoops
        2 -> if (scheduleEnabled) 1 else 0
        3 -> scheduledTime
        4 -> ambientVolumePercent
        else -> 0
    }

    fun changeSetting(action: Int) {
        when (action) {
            0 -> volumePercent = (volumePercent - 10).coerceAtLeast(0)
            1 -> volumePercent = (volumePercent + 10).coerceAtMost(100)
            2 -> performanceLoops = (performanceLoops - 1).coerceAtLeast(1)
            3 -> performanceLoops = (performanceLoops + 1).coerceAtMost(10)
            4 -> scheduleEnabled = !scheduleEnabled
            5 -> scheduledTime = Math.floorMod(scheduledTime - 100, 24_000)
            6 -> scheduledTime = Math.floorMod(scheduledTime + 100, 24_000)
            7 -> ambientVolumePercent = (ambientVolumePercent - 10).coerceAtLeast(0)
            8 -> ambientVolumePercent = (ambientVolumePercent + 10).coerceAtMost(100)
        }
        updateActivePerformanceSettings()
        setChanged()
    }

    private fun updateActivePerformanceSettings() {
        val serverLevel = level as? ServerLevel ?: return
        val volume = volumePercent / 100.0f
        val ambientVolume = ambientVolumePercent / 100.0f
        val uuid = ribbitUuid
        if (uuid != null) {
            (serverLevel.getEntity(uuid) as? PerformanceStandRibbitEntity)
                ?.updatePerformanceSettings(performanceLoops, volume, ambientVolume)
        }
        inviteNearbyPonds(serverLevel)
    }

    private fun syncPerformerSettings(serverLevel: ServerLevel) {
        val uuid = ribbitUuid ?: return
        (serverLevel.getEntity(uuid) as? PerformanceStandRibbitEntity)
            ?.updatePerformanceSettings(performanceLoops, volumePercent / 100.0f, ambientVolumePercent / 100.0f)
    }

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        anchor?.let {
            tag.put("anchor", NbtUtils.writeBlockPos(it))
            tag.putInt("rotation", rotation)
        }
        originalNoteState?.let { tag.put("original_note_state", NbtUtils.writeBlockState(it)) }
        originalNoteData?.let { tag.put("original_note_data", it.copy()) }
        ribbitUuid?.let { tag.putUUID("ribbit_uuid", it) }
        tag.putLong("last_schedule_day", lastScheduleDay)
        tag.putInt("performance_loops", performanceLoops)
        tag.putInt("volume_percent", volumePercent)
        tag.putInt("ambient_volume_percent", ambientVolumePercent)
        tag.putInt("scheduled_time", scheduledTime)
        tag.putBoolean("schedule_enabled", scheduleEnabled)
        val savedActivationItems = ListTag()
        activationItems.forEach { savedActivationItems.add(it.save(registries)) }
        tag.put("activation_items", savedActivationItems)
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        anchor = NbtUtils.readBlockPos(tag, "anchor").orElse(null)
        rotation = Math.floorMod(tag.getInt("rotation"), 4)
        val blocks = registries.lookupOrThrow(Registries.BLOCK)
        originalNoteState = if (tag.contains("original_note_state")) {
            NbtUtils.readBlockState(blocks, tag.getCompound("original_note_state"))
        } else null
        originalNoteData = if (tag.contains("original_note_data")) tag.getCompound("original_note_data").copy() else null
        ribbitUuid = if (tag.hasUUID("ribbit_uuid")) tag.getUUID("ribbit_uuid") else null
        lastScheduleDay = if (tag.contains("last_schedule_day")) tag.getLong("last_schedule_day") else Long.MIN_VALUE
        performanceLoops = if (tag.contains("performance_loops")) tag.getInt("performance_loops").coerceIn(1, 10) else DEFAULT_LOOPS
        volumePercent = if (tag.contains("volume_percent")) tag.getInt("volume_percent").coerceIn(0, 100) else DEFAULT_VOLUME_PERCENT
        ambientVolumePercent = if (tag.contains("ambient_volume_percent")) tag.getInt("ambient_volume_percent").coerceIn(0, 100) else DEFAULT_AMBIENT_VOLUME_PERCENT
        scheduledTime = if (tag.contains("scheduled_time")) Math.floorMod(tag.getInt("scheduled_time"), 24_000) else DEFAULT_SCHEDULED_TIME
        scheduleEnabled = tag.getBoolean("schedule_enabled")
        activationItems.clear()
        val savedActivationItems = tag.getList("activation_items", CompoundTag.TAG_COMPOUND.toInt())
        for (index in 0 until savedActivationItems.size) {
            val stack = ItemStack.parse(registries, savedActivationItems.getCompound(index)).orElse(ItemStack.EMPTY)
            if (!stack.isEmpty) activationItems.add(stack)
        }
    }

    companion object {
        @JvmField
        val PERFORMANCE_RANGE = 16
        private const val DEFAULT_LOOPS = 1
        private const val DEFAULT_VOLUME_PERCENT = 100
        private const val DEFAULT_AMBIENT_VOLUME_PERCENT = 100
        private const val DEFAULT_SCHEDULED_TIME = 6000

        @JvmStatic
        fun serverTick(level: Level, pos: BlockPos, state: BlockState, stand: PerformanceStandBlockEntity) {
            val serverLevel = level as? ServerLevel ?: return
            val anchor = stand.anchor ?: return
            PerformanceStandStructure.track(level, anchor, stand.rotation)
            stand.syncPerformerSettings(serverLevel)
            stand.checkScheduledPerformance(serverLevel)
            if (serverLevel.gameTime % 20L == 0L) stand.inviteNearbyPonds(serverLevel)
        }
    }
}
