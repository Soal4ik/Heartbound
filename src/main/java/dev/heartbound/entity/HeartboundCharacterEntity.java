package dev.heartbound.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

public class HeartboundCharacterEntity extends Entity {

    private String definitionId = "";
    private UUID instanceId = null;
    private UUID ownerId = null;

    private static final double FOLLOW_START_DISTANCE = 2.5;
    private static final double FOLLOW_SPEED = 0.10;

    public HeartboundCharacterEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public void setDefinitionId(String definitionId) {
        this.definitionId = definitionId;
    }

    public String getDefinitionId() {
        return definitionId;
    }

    public void setInstanceId(UUID instanceId) {
        this.instanceId = instanceId;
    }

    public UUID getInstanceId() {
        return instanceId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    @Override
    public void tick() {
        super.tick();

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (this.ownerId == null) {
            return;
        }

        ServerPlayer owner = serverLevel.getServer()
                .getPlayerList()
                .getPlayer(this.ownerId);

        if (owner == null || owner.level() != serverLevel) {
            return;
        }

        double dx = owner.getX() - this.getX();
        double dz = owner.getZ() - this.getZ();
        double distanceSquared = dx * dx + dz * dz;

        if (distanceSquared <= FOLLOW_START_DISTANCE * FOLLOW_START_DISTANCE) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }

        double distance = Math.sqrt(distanceSquared);
        double moveX = dx / distance * FOLLOW_SPEED;
        double moveZ = dz / distance * FOLLOW_SPEED;

        this.setDeltaMovement(moveX, 0.0, moveZ);

        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI) - 90.0);
        this.setYRot(yaw);
        this.setYHeadRot(yaw);

        this.move(MoverType.SELF, new Vec3(moveX, 0.0, moveZ));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // Нет синхронизируемых данных.
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("definition_id", this.definitionId);

        if (this.instanceId != null) {
            output.putString("instance_id", this.instanceId.toString());
        }

        if (this.ownerId != null) {
            output.putString("owner_id", this.ownerId.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.definitionId = input.getStringOr("definition_id", "");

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
                this.ownerId = UUID.fromString(ownerIdStr);
            } catch (IllegalArgumentException e) {
                this.ownerId = null;
            }
        } else {
            this.ownerId = null;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        return false;
    }
}