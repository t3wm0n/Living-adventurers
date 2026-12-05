package dev.livingadventurers.entity;

import dev.livingadventurers.guild.QuestManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Tavern staff: merchant, smith, alchemist or scholar, each with its own counter. */
public class GuildTraderEntity extends GuildmasterEntity {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(GuildTraderEntity.class, EntityDataSerializers.INT);

    public GuildTraderEntity(EntityType<? extends GuildmasterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
    }

    public StaffRole role() {
        return StaffRole.byIndex(entityData.get(ROLE));
    }

    public void setRole(StaffRole role) {
        entityData.set(ROLE, role.ordinal());
    }

    @Override
    protected StaffRole shopRole() {
        return role();
    }

    @Override
    public Component getTypeName() {
        return Component.translatable("entity.livingadventurers.staff." + role().id());
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (QuestManager.quests(serverPlayer).member()) openShop(serverPlayer);
            else serverPlayer.sendSystemMessage(Component.translatable("guild.livingadventurers.not_member"));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Role", entityData.get(ROLE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(ROLE, tag.getInt("Role"));
    }
}
