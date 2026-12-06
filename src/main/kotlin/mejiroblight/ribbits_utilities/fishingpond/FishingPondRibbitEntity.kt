package mejiroblight.ribbits_utilities.fishingpond

import com.yungnickyoung.minecraft.ribbits.entity.RibbitEntity
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitGoHomeGoal
import com.yungnickyoung.minecraft.ribbits.entity.goal.RibbitPlayMusicGoal
import mejiroblight.ribbits_utilities.RibbitsUtilitiesGameplayConfig
import mejiroblight.ribbits_utilities.music.TriggeredRibbitMusic
import mejiroblight.ribbits_utilities.performancestand.PerformanceStandRibbitEntity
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

class FishingPondRibbitEntity(entityType: EntityType<RibbitEntity>, level: Level) :
    RibbitEntity(entityType, level) {
    private var triggeredMusicGoal: TriggeredMusicGoal? = null
    private var musicRequested = false
    private var musicGoalRunning = false
    private var removingWithPond = false
    private var musicGoalTicks = 0
    private var requestedPerformanceDurationTicks = RibbitsUtilitiesGameplayConfig.musicLoopTicks()
    private var performanceStandMember = false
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
    }

    override fun registerGoals() {
        super.registerGoals()
        goalSelector.removeAllGoals { it is RibbitPlayMusicGoal }
        TriggeredMusicGoal().also {
            triggeredMusicGoal = it
            goalSelector.addGoal(1, it)
        }
    }

    override fun reassessGoals() {
        super.reassessGoals()
        goalSelector.removeAllGoals {
            (it is RibbitPlayMusicGoal && it !== triggeredMusicGoal) || it is RibbitGoHomeGoal
        }
    }

    override fun tick() {
        super.tick()
        if (pose != Pose.SITTING) pose = Pose.SITTING
        if (!level().isClientSide && level() is ServerLevel) {
            updateMusicTriggers(level() as ServerLevel)
        }
    }

    fun isPlayingMusicSession(): Boolean = playingInstrument

    fun requestMaracaMusic(master: RibbitEntity? = null) {
        if (!isAlive || musicGoalRunning || playingInstrument) return
        if (master is PerformanceStandRibbitEntity &&
            performanceStandMember && masterRibbit === master
        ) return
        if (master != null && master !== this) {
            if (!master.isAlive || !master.playingInstrument || master.isBandFull) return
            setMasterRibbit(master)
            requestedAsBandMember = true
        } else {
            setMasterRibbit(this)
            requestedAsBandMember = false
        }
        performanceStandMember = false
        musicRequested = true
    }

    fun forceJoinMusicFromPerformanceStand(
        performer: PerformanceStandRibbitEntity,
        loops: Int,
        volume: Float
    ) {
        if (!isAlive || !performer.isAlive) return

        val alreadyJoined = performanceStandMember && masterRibbit === performer
        if (!alreadyJoined) triggeredMusicGoal?.stop()
        requestedPerformanceDurationTicks =
            loops.coerceIn(1, 10) * RibbitsUtilitiesGameplayConfig.musicLoopTicks()
        performanceStandMember = true
        requestedAsBandMember = false
        entityData.set(MUSIC_VOLUME, volume.coerceIn(0.0f, 1.0f))
        setMasterRibbit(performer)
        if (!musicGoalRunning && !playingInstrument) musicRequested = true
    }

    fun musicVolume(): Float = entityData.get(MUSIC_VOLUME)

    fun isPerformanceStandMember(): Boolean = performanceStandMember

    override fun readAdditionalSaveData(tag: CompoundTag) {
        super.readAdditionalSaveData(tag)
        setNoAi(false)
        getAttribute(Attributes.MOVEMENT_SPEED)!!.baseValue = 0.0
    }

    private fun updateMusicTriggers(serverLevel: ServerLevel) {
        if (musicRequested || musicGoalRunning || playingInstrument) return

        val nearbyMaster = findNearbyMusicMaster(serverLevel)
        if (nearbyMaster != null) {
            setMasterRibbit(nearbyMaster)
            requestedAsBandMember = true
            musicRequested = true
        }
    }

    private fun findNearbyMusicMaster(serverLevel: ServerLevel): RibbitEntity? {
        for (candidate in serverLevel.getEntitiesOfClass(
            RibbitEntity::class.java,
            boundingBox.inflate(MUSIC_JOIN_RANGE)
        )) {
            if (candidate === this || !candidate.isAlive) continue
            val master = candidate.masterRibbit
            if (
                master != null && master !== this && master.isAlive && master.isMasterRibbit &&
                master.playingInstrument && !master.isBandFull &&
                distanceToSqr(master) <= MUSIC_JOIN_RANGE * MUSIC_JOIN_RANGE
            ) return master
        }
        return null
    }

    override fun mobInteract(player: Player, hand: InteractionHand): InteractionResult {
        if (level().isClientSide) return InteractionResult.SUCCESS
        return if (player is ServerPlayer && FishingPondStructure.openTradeSelection(this, player)) {
            InteractionResult.SUCCESS
        } else {
            InteractionResult.PASS
        }
    }

    override fun isPickable(): Boolean = isAlive

    override fun isPushable(): Boolean = false

    override fun move(type: MoverType, movement: Vec3) {
        setDeltaMovement(Vec3.ZERO)
    }

    private inner class TriggeredMusicGoal : RibbitPlayMusicGoal(
        this@FishingPondRibbitEntity,
        1.0,
        RibbitsUtilitiesGameplayConfig.musicLoopTicks(),
        RibbitsUtilitiesGameplayConfig.musicLoopTicks() + 1
    ) {
        override fun canUse(): Boolean {
            if (!musicRequested || !isAlive || isNoAi || isUmbrellaFalling || isDeadOrDying) return false
            if (requestedAsBandMember) {
                val master = masterRibbit
                if (master == null || master === this@FishingPondRibbitEntity ||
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
                musicGoalTicks < requestedPerformanceDurationTicks &&
                super.canContinueToUse()

        override fun start() {
            val master = masterRibbit
            val pendingStandMaster =
                master is PerformanceStandRibbitEntity && master.hasPendingOrPlayingMusic()
            val forcedStandMaster = performanceStandMember && master is PerformanceStandRibbitEntity
            if (
                !requestedAsBandMember &&
                master != null && master !== this@FishingPondRibbitEntity &&
                (!master.isAlive ||
                    (!master.playingInstrument && !pendingStandMaster) ||
                    (!forcedStandMaster && master.isBandFull))
            ) {
                setMasterRibbit(this@FishingPondRibbitEntity)
            }
            musicRequested = false
            musicGoalTicks = 0
            super.start()
            musicGoalRunning = TriggeredRibbitMusic.start(this@FishingPondRibbitEntity)
            if (!musicGoalRunning) super.stop()
        }

        override fun tick() {
            if (playingInstrument) musicGoalTicks++
        }

        override fun stop() {
            if (musicGoalRunning || playingInstrument) super.stop()
            musicRequested = false
            musicGoalRunning = false
            musicGoalTicks = 0
            requestedPerformanceDurationTicks = RibbitsUtilitiesGameplayConfig.musicLoopTicks()
            performanceStandMember = false
            requestedAsBandMember = false
            entityData.set(MUSIC_VOLUME, 1.0f)
        }
    }

    fun discardForPondRemoval() {
        removingWithPond = true
        discard()
    }

    override fun remove(reason: Entity.RemovalReason) {
        if (reason == Entity.RemovalReason.KILLED) return

        triggeredMusicGoal?.stop()
        if (
            !removingWithPond &&
            reason != Entity.RemovalReason.UNLOADED_TO_CHUNK &&
            reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER
        ) {
            removingWithPond = true
            FishingPondStructure.onPondFishermanRemoved(this)
        }
        super.remove(reason)
    }

    companion object {
        private const val MUSIC_JOIN_RANGE = 3.0
        private val MUSIC_VOLUME: EntityDataAccessor<Float> =
            SynchedEntityData.defineId(FishingPondRibbitEntity::class.java, EntityDataSerializers.FLOAT)
    }
}
