package dev.livingadventurers.entity;

import dev.livingadventurers.Config;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.world.GuildCamps;
import net.minecraft.server.level.ServerLevel;
import dev.livingadventurers.dialog.DialogManager;
import dev.livingadventurers.trade.GuildShop;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Stays in the guild hall and enrolls players. Cannot be killed in survival. */
public class GuildmasterEntity extends PathfinderMob implements Merchant {
    private int tavern;
    private int camps = -1;
    private int campTries;
    private Player tradingPlayer;
    private MerchantOffers offers = new MerchantOffers();

    public GuildmasterEntity(EntityType<? extends GuildmasterEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MoveTowardsRestrictionGoal(this, 0.8D));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!hasRestriction()) restrictTo(blockPosition(), 2);
        if (getType() == ModRegistry.GUILDMASTER.get() && camps != 0 && tickCount % 100 == 20 && level() instanceof ServerLevel server) {
            if (camps < 0) camps = 1 + random.nextInt(2);
            if (!Config.BASES.get() || ++campTries > 60) camps = 0;
            else if (GuildCamps.tryPlant(server, blockPosition())) camps--;
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) DialogManager.openRoot(serverPlayer, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) tag.putLong("Home", getRestrictCenter().asLong());
        tag.putInt("Tavern", tavern);
        tag.putInt("Camps", camps);
        tag.putInt("CampTries", campTries);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) restrictTo(BlockPos.of(tag.getLong("Home")), 2);
        tavern = tag.getInt("Tavern");
        if (tag.contains("Camps")) camps = tag.getInt("Camps");
        campTries = tag.getInt("CampTries");
    }

    // ---- guild shop: the stock is built for each customer when the counter opens ----

    protected StaffRole shopRole() {
        return StaffRole.TRADER;
    }

    public int tavernLevel() {
        return tavern;
    }

    public void setTavernLevel(int level) {
        tavern = level;
    }

    public void openShop(ServerPlayer player) {
        if (tradingPlayer != null && tradingPlayer != player && tradingPlayer.isAlive()
                && tradingPlayer.containerMenu != tradingPlayer.inventoryMenu) {
            player.sendSystemMessage(Component.translatable("dialog.livingadventurers.shop.busy"));
            return;
        }
        offers = GuildShop.offers(player, shopRole());
        if (offers.isEmpty()) {
            player.sendSystemMessage(Component.translatable("dialog.livingadventurers.shop.empty"));
            return;
        }
        setTradingPlayer(player);
        openTradingScreen(player, Component.translatable("dialog.livingadventurers.shop"), 1);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        tradingPlayer = player;
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return offers;
    }

    @Override
    public void overrideOffers(MerchantOffers newOffers) {
        offers = newOffers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        playSound(getNotifyTradeSound(), 1.0F, 1.0F);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }
}
