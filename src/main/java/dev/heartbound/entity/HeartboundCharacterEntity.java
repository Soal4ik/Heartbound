package dev.heartbound.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import dev.heartbound.HeartboundMod;
import dev.heartbound.entity.ai.FollowOwnerGoal;
import dev.heartbound.network.CharacterMenuOpenPayload;
import dev.heartbound.scene.SceneManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class HeartboundCharacterEntity extends PathfinderMob implements GeoEntity {

    /** Состояние сознания. */
    public enum ConsciousnessState {
        NORMAL,
        UNCONSCIOUS,
        GETTING_UP
    }

    /** Текущий приказ владельца. */
    public enum OrderState {
        FOLLOW,
        STAY
    }

    private static final EntityDataAccessor<String> DATA_DEFINITION_ID =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<Boolean> DATA_WALKING =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> DATA_RUNNING =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Byte> DATA_CONSCIOUSNESS =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.BYTE);

    /** Поворот головы относительно тела, градусы. Считается на сервере. */
    private static final EntityDataAccessor<Float> DATA_HEAD_YAW =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.FLOAT);

    /** Наклон головы, градусы (положительное — вверх). */
    private static final EntityDataAccessor<Float> DATA_HEAD_PITCH =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.FLOAT);

    /** UUID владельца строкой, чтобы клиент мог проверить право открытия меню. */
    private static final EntityDataAccessor<String> DATA_OWNER =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.STRING);

    private static final EntityDataAccessor<Byte> DATA_ORDER =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.BYTE);

    /** Клип совместной сцены; пустая строка — обычное поведение. */
    private static final EntityDataAccessor<String> DATA_SCENE_CLIP =
            SynchedEntityData.defineId(HeartboundCharacterEntity.class, EntityDataSerializers.STRING);

    private static final String ANIMATION_SUFFIX_IDLE = ".idle";
    private static final String ANIMATION_SUFFIX_WALK = ".walk";
    private static final String ANIMATION_SUFFIX_RUN = ".run";
    private static final String ANIMATION_SUFFIX_HURT = ".hurt";
    private static final String ANIMATION_SUFFIX_UNCONSCIOUS = ".unconscious";
    private static final String ANIMATION_SUFFIX_RECOVERY = ".recovery";

    public static final double WALK_SPEED_MODIFIER = 0.7D;
    public static final double RUN_SPEED_MODIFIER = 1.0D;

    /** Дальность, в пределах которой персонаж смотрит на владельца. */
    private static final double HEAD_TRACK_DISTANCE = 6.0D;
    private static final float MAX_HEAD_YAW = 65.0F;
    private static final float MAX_HEAD_PITCH = 25.0F;
    /** Максимальный шаг поворота головы за тик, градусы. */
    private static final float HEAD_TURN_SPEED = 6.0F;

    /** Длительность состояния GETTING_UP в тиках. */
    private static final int GETTING_UP_TICKS = 20;

    private static final double MOVEMENT_EPSILON_SQR = 1.0E-4;

    private static final boolean DEBUG_SYNC = true;
    private static final boolean ENABLE_ANIMATIONS = true;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private Boolean lastLoggedWalking = null;
    private Boolean lastLoggedRunning = null;
    private ConsciousnessState lastLoggedState = null;
    private boolean loggedDefinitionId = false;

    private String animationPrefix = null;
    private AnimationSet animationSet = null;
    private RawAnimation sceneAnimation = null;
    private String sceneAnimationClip = "";

    private boolean runIntent = false;
    private int gettingUpTicks = 0;

    private UUID instanceId = null;
    private UUID ownerId = null;

    public HeartboundCharacterEntity(EntityType<? extends HeartboundCharacterEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    // ----- Атрибуты -----

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    // ----- Навигация и цели -----

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, WALK_SPEED_MODIFIER, RUN_SPEED_MODIFIER));
    }

    // ----- GeoEntity -----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (!ENABLE_ANIMATIONS) {
            return;
        }

        AnimationSet animations = animations();

        controllers.add(new AnimationController<HeartboundCharacterEntity>(
                "movement",
                5,
                state -> {
                    HeartboundCharacterEntity entity = state.animatable();
                    AnimationSet current = entity.animations();

                    ConsciousnessState consciousness = entity.getConsciousnessState();
                    if (entity.isInScene()) {
                        return state.setAndContinue(entity.sceneAnimation());
                    }
                    if (consciousness == ConsciousnessState.GETTING_UP) {
                        return state.setAndContinue(current.recovery());
                    }
                    if (consciousness == ConsciousnessState.UNCONSCIOUS) {
                        return state.setAndContinue(current.unconscious());
                    }

                    if (state.controller().isPlayingTriggeredAnimation()) {
                        return PlayState.CONTINUE;
                    }

                    if (entity.isRunning()) {
                        return state.setAndContinue(current.run());
                    }
                    if (entity.isWalking()) {
                        return state.setAndContinue(current.walk());
                    }
                    return state.setAndContinue(current.idle());
                }
        ).receiveTriggeredAnimations().triggerableAnim("hurt", animations.hurt()));
    }

    public boolean isInScene() {
        return !this.entityData.get(DATA_SCENE_CLIP).isEmpty();
    }

    public String getSceneClip() {
        return this.entityData.get(DATA_SCENE_CLIP);
    }

    public void startScene(String clip) {
        this.entityData.set(DATA_SCENE_CLIP, clip == null ? "" : clip);
        this.sceneAnimation = null;
        this.sceneAnimationClip = "";
        this.getNavigation().stop();
        this.setWalking(false);
        this.setRunning(false);
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
    }

    public void endScene() {
        this.entityData.set(DATA_SCENE_CLIP, "");
        this.sceneAnimation = null;
        this.sceneAnimationClip = "";
    }

    private RawAnimation sceneAnimation() {
        String clip = getSceneClip();
        if (this.sceneAnimation == null || !clip.equals(this.sceneAnimationClip)) {
            this.sceneAnimation = RawAnimation.begin().thenPlay(clip);
            this.sceneAnimationClip = clip;
        }
        return this.sceneAnimation;
    }

    private AnimationSet animations() {
        String definitionId = getDefinitionId();
        if (animationSet != null && definitionId.equals(this.animationPrefix)) {
            return animationSet;
        }

        String prefix = "animation." + definitionId.replace(':', '.');
        this.animationPrefix = definitionId;
        this.animationSet = new AnimationSet(
                RawAnimation.begin().thenLoop(prefix + ANIMATION_SUFFIX_IDLE),
                RawAnimation.begin().thenLoop(prefix + ANIMATION_SUFFIX_WALK),
                RawAnimation.begin().thenLoop(prefix + ANIMATION_SUFFIX_RUN),
                RawAnimation.begin().thenPlay(prefix + ANIMATION_SUFFIX_HURT),
                // Падение проигрывается один раз, затем удерживается последний кадр.
                RawAnimation.begin().thenPlayAndHold(prefix + ANIMATION_SUFFIX_UNCONSCIOUS),
                RawAnimation.begin().thenPlay(prefix + ANIMATION_SUFFIX_RECOVERY)
        );
        return animationSet;
    }

    private record AnimationSet(
            RawAnimation idle,
            RawAnimation walk,
            RawAnimation run,
            RawAnimation hurt,
            RawAnimation unconscious,
            RawAnimation recovery
    ) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    // ----- Идентичность -----

    public void setDefinitionId(String definitionId) {
        this.entityData.set(DATA_DEFINITION_ID, definitionId == null ? "" : definitionId);
    }

    public String getDefinitionId() {
        return this.entityData.get(DATA_DEFINITION_ID);
    }

    public void setInstanceId(UUID instanceId) {
        this.instanceId = instanceId;
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
        this.entityData.set(DATA_OWNER, ownerId == null ? "" : ownerId.toString());
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerIdString() {
        return this.entityData.get(DATA_OWNER);
    }

    public boolean isOwnedBy(Player player) {
        if (player == null) {
            return false;
        }
        if (!this.level().isClientSide() && this.ownerId != null) {
            return this.ownerId.equals(player.getUUID());
        }
        return player.getUUID().toString().equals(getOwnerIdString());
    }

    public OrderState getOrderState() {
        int index = this.entityData.get(DATA_ORDER);
        OrderState[] values = OrderState.values();
        return index >= 0 && index < values.length ? values[index] : OrderState.FOLLOW;
    }

    public void setOrderState(OrderState state) {
        this.entityData.set(DATA_ORDER, (byte) state.ordinal());

        if (state == OrderState.STAY) {
            this.getNavigation().stop();
        }
    }

    @Nullable
    public ServerPlayer getOwnerServerPlayer() {
        if (this.ownerId == null || !(this.level() instanceof ServerLevel serverLevel)) {
            return null;
        }

        ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(this.ownerId);
        if (player == null || player.level() != serverLevel || player.isSpectator()) {
            return null;
        }
        return player;
    }

    // ----- Состояние сознания -----

    public ConsciousnessState getConsciousnessState() {
        int index = this.entityData.get(DATA_CONSCIOUSNESS);
        ConsciousnessState[] values = ConsciousnessState.values();
        return index >= 0 && index < values.length ? values[index] : ConsciousnessState.NORMAL;
    }

    private void setConsciousnessState(ConsciousnessState state) {
        this.entityData.set(DATA_CONSCIOUSNESS, (byte) state.ordinal());
    }

    public boolean isNormal() {
        return getConsciousnessState() == ConsciousnessState.NORMAL;
    }

    public boolean isUnconscious() {
        return getConsciousnessState() == ConsciousnessState.UNCONSCIOUS;
    }

    public boolean isGettingUp() {
        return getConsciousnessState() == ConsciousnessState.GETTING_UP;
    }

    /** Переход в бессознательное состояние вместо смерти. */
    private void enterUnconscious() {
        if (this.isUnconscious()) {
            return;
        }

        setConsciousnessState(ConsciousnessState.UNCONSCIOUS);
        this.gettingUpTicks = 0;
        this.runIntent = false;
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        this.getNavigation().stop();
        this.setWalking(false);
        this.setRunning(false);
        setHeadAngles(0.0F, 0.0F);

        HeartboundMod.LOGGER.info("Heartbound: {} перешёл в UNCONSCIOUS", this.getUUID());
    }

    /** Серверное восстановление: лечит и сразу возвращает в NORMAL (без gotup). */
    public void revive() {
        if (!(this.level() instanceof ServerLevel) || this.isRemoved()) {
            return;
        }

        this.setHealth(this.getMaxHealth());
        this.gettingUpTicks = GETTING_UP_TICKS;
        setConsciousnessState(ConsciousnessState.GETTING_UP);
        this.runIntent = false;
        this.getNavigation().stop();
        this.setWalking(false);
        this.setRunning(false);
        setHeadAngles(0.0F, 0.0F);

        HeartboundMod.LOGGER.info("Heartbound: {} начинает восстановление (GETTING_UP)", this.getUUID());
    }

    // ----- Голова -----

    public float getHeadYaw() {
        return this.entityData.get(DATA_HEAD_YAW);
    }

    public float getHeadPitch() {
        return this.entityData.get(DATA_HEAD_PITCH);
    }

    private void setHeadAngles(float yaw, float pitch) {
        if (this.entityData.get(DATA_HEAD_YAW) != yaw) {
            this.entityData.set(DATA_HEAD_YAW, yaw);
        }
        if (this.entityData.get(DATA_HEAD_PITCH) != pitch) {
            this.entityData.set(DATA_HEAD_PITCH, pitch);
        }
    }

    private void updateHeadTracking() {
        float targetYaw = 0.0F;
        float targetPitch = 0.0F;

        ServerPlayer owner = getOwnerServerPlayer();
        if (owner != null && this.distanceToSqr(owner) <= HEAD_TRACK_DISTANCE * HEAD_TRACK_DISTANCE) {
            double dx = owner.getX() - this.getX();
            double dz = owner.getZ() - this.getZ();
            double dy = owner.getEyeY() - this.getEyeY();
            double horizontal = Math.sqrt(dx * dx + dz * dz);

            float absoluteYaw = (float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            targetYaw = Mth.clamp(Mth.wrapDegrees(absoluteYaw - this.yBodyRot), -MAX_HEAD_YAW, MAX_HEAD_YAW);

            if (horizontal > 1.0E-4D) {
                targetPitch = Mth.clamp(
                        (float) (-Math.atan2(dy, horizontal) * (180.0D / Math.PI)),
                        -MAX_HEAD_PITCH,
                        MAX_HEAD_PITCH
                );
            }
        }

        setHeadAngles(
                approach(getHeadYaw(), targetYaw, HEAD_TURN_SPEED),
                approach(getHeadPitch(), targetPitch, HEAD_TURN_SPEED)
        );
    }

    private static float approach(float current, float target, float maxStep) {
        float delta = Mth.clamp(Mth.wrapDegrees(target - current), -maxStep, maxStep);
        return Mth.wrapDegrees(current + delta);
    }

    // ----- Движение -----

    public boolean isWalking() {
        return this.entityData.get(DATA_WALKING);
    }

    private void setWalking(boolean walking) {
        if (this.entityData.get(DATA_WALKING) != walking) {
            this.entityData.set(DATA_WALKING, walking);
        }
    }

    public boolean isRunning() {
        return this.entityData.get(DATA_RUNNING);
    }

    private void setRunning(boolean running) {
        if (this.entityData.get(DATA_RUNNING) != running) {
            this.entityData.set(DATA_RUNNING, running);
        }
    }

    public void setRunIntent(boolean runIntent) {
        this.runIntent = runIntent;
    }

    // ----- Тик -----

    @Override
    public void tick() {
        double beforeX = this.getX();
        double beforeZ = this.getZ();

        super.tick();

        if (this.level().isClientSide()) {
            debugClientSync();
            return;
        }

        switch (getConsciousnessState()) {
            case UNCONSCIOUS -> {
                this.runIntent = false;
                this.getNavigation().stop();
                setWalking(false);
                setRunning(false);
            }
            case GETTING_UP -> {
                this.runIntent = false;
                setWalking(false);
                setRunning(false);

                if (--this.gettingUpTicks <= 0) {
                    setConsciousnessState(ConsciousnessState.NORMAL);
                }
            }
            case NORMAL -> {
                if (this.isInScene()) {
                    this.getNavigation().stop();
                    setWalking(false);
                    setRunning(false);
                    this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
                } else {
                    double movedX = this.getX() - beforeX;
                    double movedZ = this.getZ() - beforeZ;

                    boolean moving = movedX * movedX + movedZ * movedZ > MOVEMENT_EPSILON_SQR;
                    setWalking(moving);
                    setRunning(moving && this.runIntent);
                    updateHeadTracking();
                }
            }
        }
    }

    // ----- Урон и смерть -----

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        if (this.isInScene()) {
            SceneManager.interruptCompanion(this);
            return false;
        }
        if (!this.isNormal()) {
            return false;
        }

        boolean accepted = super.hurtServer(level, damageSource, amount);

        if (accepted && this.isNormal() && ENABLE_ANIMATIONS) {
            this.triggerAnim("movement", "hurt");
        }

        return accepted;
    }

    @Override
    public void setHealth(float health) {
        if (!this.level().isClientSide()
                && health <= 0.0F
                && this.isNormal()
                && !this.isRemoved()) {
            this.enterUnconscious();
            super.setHealth(1.0F);
            return;
        }

        super.setHealth(health);
    }

    @Override
    public void die(DamageSource cause) {
        if (!this.level().isClientSide() && this.isNormal()) {
            this.enterUnconscious();
            super.setHealth(1.0F);
            return;
        }

        super.die(cause);
    }

    @Override
    protected int getBaseExperienceReward(ServerLevel level) {
        return 0;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isInScene()) {
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!this.isOwnedBy(player)) {
            return InteractionResult.PASS;
        }

        if (!this.level().isClientSide() && player instanceof ServerPlayer serverPlayer) {
            ServerPlayNetworking.send(serverPlayer, new CharacterMenuOpenPayload(this.getId()));
        }

        return InteractionResult.SUCCESS;
    }

    // ----- Синхронизация -----

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DEFINITION_ID, "");
        builder.define(DATA_WALKING, false);
        builder.define(DATA_RUNNING, false);
        builder.define(DATA_CONSCIOUSNESS, (byte) ConsciousnessState.NORMAL.ordinal());
        builder.define(DATA_HEAD_YAW, 0.0F);
        builder.define(DATA_HEAD_PITCH, 0.0F);
        builder.define(DATA_OWNER, "");
        builder.define(DATA_ORDER, (byte) OrderState.FOLLOW.ordinal());
        builder.define(DATA_SCENE_CLIP, "");
    }

    // ----- Сохранение -----

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);

        output.putString("definition_id", getDefinitionId());
        output.putString("consciousness", getConsciousnessState().name());
        output.putString("order", getOrderState().name());

        if (this.instanceId != null) {
            output.putString("instance_id", this.instanceId.toString());
        }

        if (this.ownerId != null) {
            output.putString("owner_id", this.ownerId.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // Активная сцена не сохраняется: после загрузки персонаж ведёт себя обычно.
        endScene();

        // Миграция старых миров: прежняя версия сущности сохраняла NoGravity=true.
        this.setNoGravity(false);

        setDefinitionId(input.getStringOr("definition_id", ""));

        String consciousnessName = input.getStringOr("consciousness", ConsciousnessState.NORMAL.name());
        ConsciousnessState loaded;
        try {
            loaded = ConsciousnessState.valueOf(consciousnessName);
        } catch (IllegalArgumentException e) {
            loaded = ConsciousnessState.NORMAL;
        }
        // Незавершённый подъём не сохраняем: после загрузки персонаж просто стоит.
        if (loaded == ConsciousnessState.GETTING_UP) {
            loaded = ConsciousnessState.NORMAL;
        }
        setConsciousnessState(loaded);

        String orderName = input.getStringOr("order", OrderState.FOLLOW.name());
        OrderState loadedOrder;
        try {
            loadedOrder = OrderState.valueOf(orderName);
        } catch (IllegalArgumentException e) {
            loadedOrder = OrderState.FOLLOW;
        }
        setOrderState(loadedOrder);

        String instIdStr = input.getStringOr("instance_id", "");
        if (!instIdStr.isEmpty()) {
            try {
                this.instanceId = UUID.fromString(instIdStr);
            } catch (IllegalArgumentException e) {
                this.instanceId = null;
            }
        } else {
            this.instanceId = null;
        }

        String ownerIdStr = input.getStringOr("owner_id", "");
        if (!ownerIdStr.isEmpty()) {
            try {
                setOwnerId(UUID.fromString(ownerIdStr));
            } catch (IllegalArgumentException e) {
                setOwnerId(null);
            }
        } else {
            setOwnerId(null);
        }
    }

    // ----- Временная диагностика -----

    private void debugClientSync() {
        if (!DEBUG_SYNC) {
            return;
        }

        String id = getDefinitionId();
        if (!loggedDefinitionId && !id.isEmpty()) {
            loggedDefinitionId = true;
            HeartboundMod.LOGGER.info(
                    "[sync] client: definition_id='{}', entityId={}", id, this.getId());
        }

        boolean walking = isWalking();
        boolean running = isRunning();
        ConsciousnessState state = getConsciousnessState();

        if (lastLoggedWalking == null
                || lastLoggedWalking.booleanValue() != walking
                || lastLoggedRunning == null
                || lastLoggedRunning.booleanValue() != running
                || lastLoggedState != state) {
            lastLoggedWalking = walking;
            lastLoggedRunning = running;
            lastLoggedState = state;
            HeartboundMod.LOGGER.info(
                    "[sync] client: walking={}, running={}, state={}, entityId={}",
                    walking, running, state, this.getId());
        }
    }
}
