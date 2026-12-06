package mejiroblight.ribbits_utilities.performancestand

import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig
import mejiroblight.ribbits_utilities.music.TriggeredRibbitMusic
import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitGoHomeGoal
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal
import mejiroblight.ribbits_utilities.fishingpond.FishingPondRibbitEntity
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MoverType
import net.minecraft.world.entity.Pose
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3

class PerformanceStandRibbitEntity(entityType: EntityType<RibbitEntity>, level: Level) :
    RibbitEntity(entityType, level) {
    private var controlPos: BlockPos? = null
    private var musicRequested = false
    private var musicGoalRunning = false
    private var removingWithStand = false
    private var musicGoalTicks = 0
    private var performanceLoops = 1
    private var requestedAsBandMember = false

    init {
        getAttribute(Attributes.MOVEMENT_SPEED)!!.baseValue = 0.0
        isNoGravity = true
        noPhysics = true
        isInvulnerable = true
        pose = Pose.SITTING
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        super.defineSynchedData(builder)
        builder.define(MUSIC_VOLUME, 1.0f)
        builder.define(AMBIENT_VOLUME, 1.0f)
    }

    override fun registerGoals() {
        super.registerGoals()
        goalSelector.removeAllGoals { it is RibbitPlayMusicGoal }
        goalSelector.addGoal(1, StandMusicGoal())
    }

    override fun reassessGoals() {
        super.reassessGoals()
        goalSelector.removeAllGoals { it is RibbitPlayMusicGoal || it is RibbitGoHomeGoal }
        goalSelector.addGoal(1, StandMusicGoal())
    }

    override fun tick() {
        super.tick()
        if (pose != Pose.SITTING) pose = Pose.SITTING
    }

    fun setStationControlPos(pos: BlockPos) {
        controlPos = pos.immutable()
    }

    fun stationControlPos(): BlockPos? = controlPos

    fun startPerformance(loops: Int, volume: Float, ambientVolume: Float) {
        if (musicGoalRunning || !isAlive) return
        updatePerformanceSettings(loops, volume, ambientVolume)
        requestedAsBandMember = false
        setMasterRibbit(this)
        musicRequested = true
    }

    fun requestMaracaMusic(master: RibbitEntity? = null) {
        if (!isAlive || musicGoalRunning || getPlayingInstrument()) return
        if (master != null && master !== this) {
            if (!master.isAlive || !master.playingInstrument || master.isBandFull) return
            setMasterRibbit(master)
            requestedAsBandMember = true
        } else {
            setMasterRibbit(this)
            requestedAsBandMember = false
        }
        musicRequested = true
    }

    fun updatePerformanceSettings(loops: Int, volume: Float, ambientVolume: Float) {
        performanceLoops = loops.coerceIn(1, 10)
        entityData.set(MUSIC_VOLUME, volume.coerceIn(0.0f, 1.0f))
        entityData.set(AMBIENT_VOLUME, ambientVolume.coerceIn(0.0f, 1.0f))
    }

    fun musicVolume(): Float = entityData.get(MUSIC_VOLUME)

    fun ambientVolume(): Float = entityData.get(AMBIENT_VOLUME)

    fun isPlayingMusicSession(): Boolean = getPlayingInstrument()

    fun hasPendingOrPlayingMusic(): Boolean = musicRequested || musicGoalRunning || getPlayingInstrument()

    fun inviteNearbyPondRibbits(serverLevel: ServerLevel) {
        if (!isPlayingMusicSession() || masterRibbit !== this) return
        val range = PerformanceStandBlockEntity.PERFORMANCE_RANGE.toDouble()
        serverLevel.getEntitiesOfClass(
            FishingPondRibbitEntity::class.java,
            boundingBox.inflate(range)
        ) { ribbit ->
            ribbit.distanceToSqr(this) <= range * range
        }.forEach { ribbit ->
            ribbit.forceJoinMusicFromPerformanceStand(
                this,
                performanceLoops,
                musicVolume()
            )
        }
    }

    override fun addAdditionalSaveData(tag: CompoundTag) {
        super.addAdditionalSaveData(tag)
        controlPos?.let { tag.putLong("stand_control_pos", it.asLong()) }
        tag.putInt("performance_loops", performanceLoops)
        tag.putFloat("music_volume", musicVolume())
        tag.putFloat("ambient_volume", ambientVolume())
    }

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        isNoAi = false
        getAttribute(Attributes.MOVEMENT_SPEED)!!.baseValue = 0.0
        if (tag.contains("stand_control_pos")) controlPos = BlockPos.of(tag.getLong("stand_control_pos"))
        if (tag.contains("performance_loops")) performanceLoops = tag.getInt("performance_loops").coerceIn(1, 10)
        val volume = if (tag.contains("music_volume")) tag.getFloat("music_volume") else 1.0f
        val ambient = if (tag.contains("ambient_volume")) tag.getFloat("ambient_volume") else 1.0f
        entityData.set(MUSIC_VOLUME, volume.coerceIn(0.0f, 1.0f))
        entityData.set(AMBIENT_VOLUME, ambient.coerceIn(0.0f, 1.0f))
    }

    override fun mobInteract(player: Player, hand: InteractionHand): InteractionResult {
        if (level().isClientSide) return InteractionResult.SUCCESS
        return if (player is ServerPlayer && PerformanceStandStructure.openSettings(this, player)) {
            InteractionResult.SUCCESS
        } else InteractionResult.PASS
    }

    override fun isPickable(): Boolean = isAlive

    override fun isPushable(): Boolean = false

    override fun move(type: MoverType, movement: Vec3) {
        deltaMovement = Vec3.ZERO
    }

    fun discardForStandRemoval() {
        removingWithStand = true
        discard()
    }

    override fun remove(reason: Entity.RemovalReason) {
        if (reason == Entity.RemovalReason.KILLED ||
            reason == Entity.RemovalReason.UNLOADED_TO_CHUNK ||
            reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER
        ) {
            super.remove(reason)
            return
        }
        if (!removingWithStand) {
            removingWithStand = true
            PerformanceStandStructure.onStandRibbitRemoved(this)
        }
        super.remove(reason)
    }

    private inner class StandMusicGoal : RibbitPlayMusicGoal(this@PerformanceStandRibbitEntity, 1.0, 240, 241) {
        override fun canUse(): Boolean {
            if (!musicRequested || !isAlive || isNoAi || isUmbrellaFalling || isDeadOrDying) return false
            if (requestedAsBandMember) {
                val master = masterRibbit
                if (master == null || master === this@PerformanceStandRibbitEntity ||
                    !master.isAlive || !master.playingInstrument || master.isBandFull
                ) {
                    musicRequested = false
                    requestedAsBandMember = false
                    return false
                }
            }
            return true
        }

        override fun canContinueToUse(): Boolean =
            musicGoalRunning &&
                    musicGoalTicks < performanceLoops * RibbitsUtilitiesGameplayConfig.musicLoopTicks() &&
                    super.canContinueToUse()

        override fun start() {
            val master = getMasterRibbit()
            if (!requestedAsBandMember &&
                master != null && master !== this@PerformanceStandRibbitEntity &&
                (!master.isAlive || !master.getPlayingInstrument() || master.isBandFull)
            ) {
                setMasterRibbit(this@PerformanceStandRibbitEntity)
            }
            musicRequested = false
            musicGoalTicks = 0
            super.start()
            musicGoalRunning = TriggeredRibbitMusic.start(this@PerformanceStandRibbitEntity)
            if (!musicGoalRunning) {
                super.stop()
            } else if (level() is ServerLevel) {
                inviteNearbyPondRibbits(level() as ServerLevel)
            }
        }

        override fun tick() {
            if (!isInWater) super.tick()
            if (getPlayingInstrument()) musicGoalTicks++
        }

        override fun stop() {
            if (musicGoalRunning || getPlayingInstrument()) super.stop()
            musicRequested = false
            musicGoalRunning = false
            musicGoalTicks = 0
            requestedAsBandMember = false
        }
    }

    companion object {
        private val MUSIC_VOLUME: EntityDataAccessor<Float> =
            SynchedEntityData.defineId(PerformanceStandRibbitEntity::class.java, EntityDataSerializers.FLOAT)
        private val AMBIENT_VOLUME: EntityDataAccessor<Float> =
            SynchedEntityData.defineId(PerformanceStandRibbitEntity::class.java, EntityDataSerializers.FLOAT)
    }
}
