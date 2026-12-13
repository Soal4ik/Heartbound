package dev.heartbound.entity.ai;

import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * Следование за владельцем через стандартную навигацию Mob.
 *
 * Маршрут не пересчитывается каждый тик: цель задаёт новую точку только когда
 * предыдущий путь завершён или истёк интервал пересчёта.
 */
public class FollowOwnerGoal extends Goal {

    /** Начинает следование, когда владелец дальше этого расстояния. */
    private static final double START_DISTANCE_SQR = 6.0D * 6.0D;

    /** Прекращает следование, когда подошёл достаточно близко (гистерезис против дрожания). */
    private static final double STOP_DISTANCE_SQR = 3.0D * 3.0D;

    /** Дальше этого расстояния персонаж переходит на бег. */
    private static final double RUN_DISTANCE_SQR = 8.0D * 8.0D;

    /** Как часто переназначать точку маршрута, в тиках. */
    private static final int RECALC_INTERVAL_TICKS = 10;

    private final HeartboundCharacterEntity mob;
    private final double walkSpeedModifier;
    private final double runSpeedModifier;

    private int recalcTicks;

    public FollowOwnerGoal(HeartboundCharacterEntity mob, double walkSpeedModifier, double runSpeedModifier) {
        this.mob = mob;
        this.walkSpeedModifier = walkSpeedModifier;
        this.runSpeedModifier = runSpeedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.mob.isNormal()
                || this.mob.isInScene()
                || this.mob.getOrderState() != HeartboundCharacterEntity.OrderState.FOLLOW) {
            return false;
        }
        ServerPlayer owner = this.mob.getOwnerServerPlayer();
        return owner != null && this.mob.distanceToSqr(owner) > START_DISTANCE_SQR;
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.mob.isNormal()
                || this.mob.isInScene()
                || this.mob.getOrderState() != HeartboundCharacterEntity.OrderState.FOLLOW) {
            return false;
        }
        ServerPlayer owner = this.mob.getOwnerServerPlayer();
        return owner != null && this.mob.distanceToSqr(owner) > STOP_DISTANCE_SQR;
    }

    @Override
    public void start() {
        this.recalcTicks = 0;
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        this.mob.setRunIntent(false);
    }

    @Override
    public void tick() {
        ServerPlayer owner = this.mob.getOwnerServerPlayer();
        if (owner == null) {
            this.stop();
            return;
        }

        this.mob.getLookControl().setLookAt(owner, 10.0F, 30.0F);

        boolean run = owner.isSprinting() || this.mob.distanceToSqr(owner) > RUN_DISTANCE_SQR;
        this.mob.setRunIntent(run);

        if (--this.recalcTicks <= 0 || this.mob.getNavigation().isDone()) {
            this.mob.getNavigation().moveTo(owner, run ? this.runSpeedModifier : this.walkSpeedModifier);
            this.recalcTicks = RECALC_INTERVAL_TICKS;
        }
    }
}
