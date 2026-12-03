package dev.heartbound.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

public class HeartboundCharacterEntity extends Entity {

    private String definitionId = "";
    private UUID instanceId = null;

    public HeartboundCharacterEntity(EntityType<?> type, Level level) {
        super(type, level);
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // Нет синхронизируемых данных
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("definition_id", this.definitionId);
        if (this.instanceId != null) {
            output.putString("instance_id", this.instanceId.toString());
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
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        return false;
    }
}