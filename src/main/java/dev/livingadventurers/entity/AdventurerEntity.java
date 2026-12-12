package dev.livingadventurers.entity;

import dev.livingadventurers.Config;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.compat.apotheosis.ApotheosisCompat;
import dev.livingadventurers.compat.mrpg.MobSpells;
import dev.livingadventurers.compat.mrpg.SpellBooks;
import dev.livingadventurers.compat.spellengine.SpellEngineCompat;
import dev.livingadventurers.core.AdventurerData;
import dev.livingadventurers.core.AdventurerRank;
import dev.livingadventurers.core.CombatStyle;
import dev.livingadventurers.core.RankSettings;
import dev.livingadventurers.dialog.DialogManager;
import dev.livingadventurers.dialog.DialogMenu;
import dev.livingadventurers.entity.ai.DrinkPotionGoal;
import dev.livingadventurers.entity.ai.FollowGroupGoal;
import dev.livingadventurers.entity.ai.RangedCombatGoal;
import dev.livingadventurers.entity.ai.WarriorCombatGoal;
import dev.livingadventurers.gear.Loadout;
import dev.livingadventurers.trade.AdventurerTrades;
import dev.livingadventurers.world.WorldProgressionData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

public class AdventurerEntity extends PathfinderMob implements RangedAttackMob, Merchant {
    public static final int SKIN_COUNT = 6;

    private static final EntityDataAccessor<Integer> RANK =
            SynchedEntityData.defineId(AdventurerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STYLE =
            SynchedEntityData.defineId(AdventurerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SKIN =
            SynchedEntityData.defineId(AdventurerEntity.class, EntityDataSerializers.INT);

    private boolean initialized;
    private boolean synced;
    private boolean spellsReady;
    private int realSpells;
    private boolean loggedFallbackCast;
    private ItemStack spellBook = ItemStack.EMPTY;
    private boolean drinking;
    private int potionCharges = 3;
    private int potionCooldown;
    @Nullable
    private BossController boss;
    @Nullable
    private Player tradingPlayer;
    @Nullable
    private int abilityCooldown;
    private MerchantOffers offers;
    private long offersCreatedAt;
    @Nullable
    private ServerPlayer conversationPartner;

    public AdventurerEntity(EntityType<? extends AdventurerEntity> type, Level level) {
        super(type, level);
        if (getNavigation() instanceof GroundPathNavigation navigation) navigation.setCanOpenDoors(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 2.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RANK, 0);
        builder.define(STYLE, 0);
        builder.define(SKIN, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new DrinkPotionGoal(this));
        goalSelector.addGoal(2, new WarriorCombatGoal(this));
        goalSelector.addGoal(2, new RangedCombatGoal(this, CombatStyle.ARCHER));
        for (CombatStyle ranged : CombatStyle.values()) {
            if (ranged.caster()) goalSelector.addGoal(2, new RangedCombatGoal(this, ranged));
        }
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8D));
        goalSelector.addGoal(5, new FollowGroupGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        // Neutral to players: they are only targeted in retaliation.
        targetSelector.addGoal(1, new HurtByTargetGoal(this, AdventurerEntity.class).setAlertOthers());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isCampThief));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
                e -> e instanceof Enemy && !(e instanceof Creeper)));
    }

    private boolean isCampThief(LivingEntity entity) {
        return data().baseId().isPresent() && level() instanceof ServerLevel server
                && WorldProgressionData.get(server).find(data().baseId().get())
                .filter(base -> base.thieves.contains(entity.getUUID())).isPresent();
    }

    public AdventurerData data() {
        return getData(ModRegistry.ADVENTURER_DATA);
    }

    public AdventurerRank rank() {
        return AdventurerRank.byIndex(entityData.get(RANK));
    }

    public CombatStyle style() {
        return CombatStyle.byIndex(entityData.get(STYLE));
    }

    public int skin() {
        return Math.floorMod(entityData.get(SKIN), SKIN_COUNT);
    }

    public boolean sameGroup(AdventurerEntity other) {
        return other != this && data().groupId().isPresent() && data().groupId().equals(other.data().groupId());
    }

    public boolean isTeammate(AdventurerEntity other) {
        return sameGroup(other) || data().baseId().isPresent() && data().baseId().equals(other.data().baseId());
    }

    public boolean hasHome() {
        return hasRestriction();
    }

    private void syncFromData() {
        entityData.set(RANK, data().rank().ordinal());
        entityData.set(STYLE, data().style().ordinal());
        boss = updateBoss(data().rank());
        synced = true;
    }

    @Nullable
    private BossController updateBoss(AdventurerRank rank) {
        if (rank.isBoss()) return boss != null ? boss : new BossController(this);
        if (boss != null) boss.discard();
        return null;
    }

    public void initialize(AdventurerRank rank, CombatStyle style, Optional<UUID> group, Optional<UUID> base) {
        setData(ModRegistry.ADVENTURER_DATA, new AdventurerData(rank, 0, style, group, base));
        entityData.set(SKIN, random.nextInt(SKIN_COUNT));
        initialized = true;
        refreshLoadout();
    }

    /** Used when a camp ranks up: new stats, gear and stock. */
    public void promote(AdventurerRank rank) {
        setData(ModRegistry.ADVENTURER_DATA, data().withRank(rank));
        refreshLoadout();
    }

    private void refreshLoadout() {
        syncFromData();
        applyAttributes();
        equip();
        spellsReady = false;
        realSpells = 0;
        potionCharges = rank().isBoss() ? 5 : 3;
        offers = null;
        setHealth(getMaxHealth());
    }

    private void applyAttributes() {
        AdventurerRank rank = data().rank();
        RankSettings settings = RankSettings.get(rank);
        Player nearest = level().getNearestPlayer(this, 128.0D);
        int steps = Math.max(0, level().getDifficulty().getId() - 1) + ApotheosisCompat.worldTier(nearest);
        double difficulty = 1.0D + steps * Config.DIFFICULTY_BONUS.get();
        setBase(Attributes.MAX_HEALTH, 20.0D * settings.health() * difficulty);
        setBase(Attributes.ATTACK_DAMAGE, 2.0D * settings.damage() * difficulty);
        setBase(Attributes.ARMOR, 2.0D * settings.armor());
        setBase(Attributes.MOVEMENT_SPEED, 0.3D + rank.ordinal() * 0.004D);
        setBase(Attributes.KNOCKBACK_RESISTANCE, rank.isBoss() ? 0.7D : 0.0D);
        switch (style()) {
            case PALADIN -> {
                setBase(Attributes.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH) * 2.2D);
                setBase(Attributes.ARMOR, getAttributeBaseValue(Attributes.ARMOR) + 4.0D);
                setBase(Attributes.MOVEMENT_SPEED, getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 0.88D);
                setBase(Attributes.KNOCKBACK_RESISTANCE, Math.max(0.4D, getAttributeBaseValue(Attributes.KNOCKBACK_RESISTANCE)));
            }
            case ASSASSIN -> {
                setBase(Attributes.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH) * 0.8D);
                setBase(Attributes.ATTACK_DAMAGE, getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 1.2D);
                setBase(Attributes.MOVEMENT_SPEED, getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 1.3D);
            }
            case PRIEST, BARD -> setBase(Attributes.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH) * 0.9D);
            default -> { }
        }
        xpReward = 5 * (rank.ordinal() + 1) * (rank.isBoss() ? 10 : 1);
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        var instance = getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    private void equip() {
        AdventurerRank rank = rank();
        for (EquipmentSlot slot : EquipmentSlot.values()) setItemSlot(slot, ItemStack.EMPTY);
        Loadout.create(style(), rank, random).forEach((slot, stack) -> equipSlot(slot, stack, rank));
        spellBook = ItemStack.EMPTY;
        ensureBook();
    }

    private String spellKey() {
        CombatStyle s = style();
        if (s == CombatStyle.MAGE) return "arcane_mage";
        return s.getSerializedName();
    }

    /** Every adventurer owns a spell book; it shows in the off hand when that is free. */
    private void ensureBook() {
        if (!(level() instanceof ServerLevel server)) return;
        if (spellBook.isEmpty() && SpellBooks.isBook(getOffhandItem())) spellBook = getOffhandItem().copy();
        if (spellBook.isEmpty()) {
            String[] table = SPELLS.get(spellKey());
            spellBook = SpellBooks.create(server, style(), getMainHandItem(), 2 + rank().ordinal(), random,
                    table == null ? java.util.List.of() : java.util.Arrays.asList(table));
        }
        if (!spellBook.isEmpty() && getOffhandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.OFFHAND, spellBook.copy());
            setDropChance(EquipmentSlot.OFFHAND, 0.05F);
        }
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] ensureBook [{} {} id={}]: main={}, off={}, spellBook={}",
                rank(), style(), getId(), getMainHandItem(), getOffhandItem(), spellBook);
    }

    private void equipSlot(EquipmentSlot slot, ItemStack stack, AdventurerRank rank) {
        if (stack.isEmpty()) return;
        int level = RankSettings.get(rank).enchantLevel();
        if (level > 0 && random.nextBoolean()) {
            stack = EnchantmentHelper.enchantItem(random, stack, level, registryAccess(),
                    registryAccess().registryOrThrow(Registries.ENCHANTMENT).getTag(EnchantmentTags.ON_RANDOM_LOOT));
        }
        if (slot == EquipmentSlot.MAINHAND && rank.atLeast(AdventurerRank.A)) {
            // S and above are guaranteed at least one gem socket, bosses two.
            int sockets = rank.isBoss() ? 2 : rank.atLeast(AdventurerRank.S) ? 1 : 0;
            stack = ApotheosisCompat.applyAffixes(stack, level().getNearestPlayer(this, 128.0D), random, sockets);
        }
        stack = dev.livingadventurers.compat.tiers.TiersCompat.apply(stack, rank.ordinal(), random);
        setItemSlot(slot, stack);
        setDropChance(slot, rank.isBoss() ? 0.25F : 0.04F);
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData groupData) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, groupData);
        if (!initialized) {
            AdventurerRank rolled = RankSettings.roll(random);
            initialize(rolled, CombatStyle.random(random, rolled), Optional.of(UUID.randomUUID()), Optional.empty());
        }
        return result;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!synced) syncFromData();
        if (!spellsReady) installSpells();
        if (potionCooldown > 0) potionCooldown--;

        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 64 * 64
                || target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            setTarget(null);
        }
        if (target == null && potionCooldown == 0 && tickCount % 40 == 0 && getHealth() < getMaxHealth()) heal(1.0F);

        Player attention = tradingPlayer != null ? tradingPlayer : activeConversationPartner();
        if (attention != null) {
            getNavigation().stop();
            getLookControl().setLookAt(attention, 30.0F, 30.0F);
        }
        if (boss != null && level() instanceof ServerLevel server) boss.tick(server);
        if (tickCount % 20 == 0) abilityCooldown = StyleAbilities.tick(this, abilityCooldown);

        if ((tickCount + getId()) % 100 == 0 && data().baseId().isPresent() && target == null
                && level() instanceof ServerLevel server) {
            followBaseProgress(server);
        }
    }

    private void followBaseProgress(ServerLevel server) {
        WorldProgressionData.get(server).find(data().baseId().orElseThrow()).ifPresent(base -> {
            if (!hasHome()) restrictTo(base.pos, 14);
            // Residents trail the camp leader's rank by at most one step.
            int minimum = base.rank.ordinal() - (Math.floorMod(getUUID().hashCode(), 3) == 0 ? 0 : 1);
            if (rank().ordinal() < minimum) promote(AdventurerRank.byIndex(minimum));
        });
    }

    // ---- potions ----

    public boolean canDrinkPotion() {
        return rank().atLeast(AdventurerRank.A) && potionCharges > 0 && potionCooldown == 0
                && getHealth() < getMaxHealth() * 0.4F;
    }

    public boolean isDrinking() {
        return drinking;
    }

    public void setDrinking(boolean value) {
        drinking = value;
    }

    public void drinkEffects() {
        playSound(SoundEvents.GENERIC_DRINK, 0.8F, 1.0F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HEART, getX(), getY() + 2.0, getZ(), 1, 0.3, 0.2, 0.3, 0);
        }
    }

    public void finishDrinking() {
        potionCharges--;
        potionCooldown = 400;
        heal(getMaxHealth() * (rank().isBoss() ? 0.12F : 0.35F));
    }

    private static final java.util.Map<String, String[]> SPELLS = java.util.Map.ofEntries(
            java.util.Map.entry("fire_mage", new String[]{"wizards:fireball", "wizards:fire_breath", "wizards:fire_meteor", "wizards:fire_wall", "wizards:fire_scorch", "wizards:fire_blast", "wizards:fire_storm"}),
            java.util.Map.entry("frost_mage", new String[]{"wizards:frostbolt", "wizards:frost_nova", "wizards:frost_shield", "wizards:frost_blizzard", "wizards:frost_shard", "wizards:frost_lance", "wizards:frost_spikes"}),
            java.util.Map.entry("arcane_mage", new String[]{"wizards:arcane_bolt", "wizards:arcane_missile", "wizards:arcane_beam", "wizards:arcane_blink", "wizards:arcane_blast", "wizards:arcane_explosion", "wizards:arcane_barrage"}),
            java.util.Map.entry("lightning_mage", new String[]{"mrpg_lib:lightning_strike_ranged", "wizards:lightning_bolt", "wizards:chain_lightning", "elemental_wizards_rpg:wind_stormdraft"}),
            java.util.Map.entry("priest", new String[]{"paladins:holy_shock", "paladins:flash_heal", "paladins:heal", "paladins:holy_beam", "paladins:circle_of_healing", "paladins:penance", "paladins:judgement"}),
            java.util.Map.entry("paladin", new String[]{"paladins:holy_shock", "paladins:judgement", "paladins:divine_protection", "paladins:battle_banner", "paladins:barrier", "paladins:holy_beam"}),
            java.util.Map.entry("archer", new String[]{"archers:magic_arrow", "archers:power_shot", "archers_expansion:dual_shot", "archers:entangling_roots", "archers:barrage", "archers:rain_of_arrows", "archers_expansion:smoldering_arrow", "archers_expansion:frozen_shot", "archers:spirit_wolf"}),
            java.util.Map.entry("warrior", new String[]{"rogues:mortal_strike", "rogues:charge", "rogues:shout", "rogues:throw", "rogues:last_stand"}),
            java.util.Map.entry("assassin", new String[]{"rogues:mutilate", "rogues:shadow_step", "rogues:slice_and_dice", "rogues:shock_powder", "rogues:throw", "rogues:vanish"}),
            java.util.Map.entry("berserker", new String[]{"berserker_rpg:bloody_strike", "berserker_rpg:apprehend", "berserker_rpg:wild_rage", "berserker_rpg:outrage", "berserker_rpg:northerners_guillotine", "berserker_rpg:blood_reckoning"}),
            java.util.Map.entry("witcher", new String[]{"witcher_rpg:aard", "witcher_rpg:igni", "witcher_rpg:quen", "witcher_rpg:rend", "witcher_rpg:whirl", "witcher_rpg:axii", "witcher_rpg:yrden", "witcher_rpg:strong_attack"}),
            java.util.Map.entry("air_mage", new String[]{"elemental_wizards_rpg:wind_gust", "elemental_wizards_rpg:wind_air_cutter", "elemental_wizards_rpg:wind_aeroblast", "elemental_wizards_rpg:wind_twister", "elemental_wizards_rpg:wind_tornado", "elemental_wizards_rpg:wind_stormdraft", "elemental_wizards_rpg:wind_windfield"}),
            java.util.Map.entry("water_mage", new String[]{"elemental_wizards_rpg:aqua_waterball", "elemental_wizards_rpg:aqua_splash", "elemental_wizards_rpg:aqua_water_whip", "elemental_wizards_rpg:aqua_bubble_beam", "elemental_wizards_rpg:aqua_hydro_beam", "elemental_wizards_rpg:aqua_tidal_wave", "elemental_wizards_rpg:aqua_springwater"}),
            java.util.Map.entry("earth_mage", new String[]{"elemental_wizards_rpg:terra_stone_throw", "elemental_wizards_rpg:terra_stone_spear", "elemental_wizards_rpg:terra_impale", "elemental_wizards_rpg:terra_shattering_stone", "elemental_wizards_rpg:terra_earthquake", "elemental_wizards_rpg:terra_drip_circle", "elemental_wizards_rpg:terra_earth_golem"}),
            java.util.Map.entry("dark_mage", new String[]{"mrpg_lib:cursed_wither_bolt", "mrpg_lib:obsidian_shards", "mrpg_lib:wither_shield", "mrpg_lib:wither_pulse_melee"}),
            java.util.Map.entry("bard", new String[]{"mrpg_lib:sirens_tears", "mrpg_lib:zephyrs_speed", "mrpg_lib:duelists_focus", "mrpg_lib:arcane_precision", "paladins:heal"}));

    private void installSpells() {
        spellsReady = true;
        if (!(level() instanceof ServerLevel server)) return;
        if (!MobSpells.available()) {
            LivingAdventurers.LOGGER.warn("[LA-SPELLS] installSpells aborted [{} {} id={}]: MobSpells={}",
                    rank(), style(), getId(), MobSpells.status());
            return;
        }
        ensureBook();
        int limit = Math.max(2, 2 + rank().ordinal());
        java.util.List<String> raw = SpellBooks.spells(server, spellBook);
        String source = "spellBook";
        if (raw.isEmpty()) {
            source = "fallback:" + spellKey();
            String[] list = SPELLS.get(spellKey());
            if (list == null) {
                LivingAdventurers.LOGGER.warn("[LA-SPELLS] installSpells [{} {} id={}]: empty book and no fallback for key={}",
                        rank(), style(), getId(), spellKey());
                return;
            }
            raw = java.util.Arrays.asList(list);
        }
        java.util.List<String> valid = new java.util.ArrayList<>();
        for (String id : raw) {
            if (MobSpells.has(this, id) && !valid.contains(id)) {
                valid.add(id);
                if (valid.size() >= limit) break;
            }
        }
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] installSpells [{} {} id={}]: source={}, raw={}, valid={} (limit={})",
                rank(), style(), getId(), source, raw, valid, limit);
        if (valid.isEmpty()) return;
        // Register higher-tier book spells first so GoalSelector prioritizes them over basic tier-1 staff spells.
        java.util.Collections.reverse(valid);
        double power = (3.0D + rank().ordinal() * 2.2D) * RankSettings.get(rank()).damage();
        realSpells = MobSpells.install(this, goalSelector, 1, valid, power);
        LivingAdventurers.LOGGER.debug("[LA-SPELLS] installSpells done [{} {} id={}]: realSpells={}",
                rank(), style(), getId(), realSpells);
    }

    // ---- combat ----

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (realSpells > 0 && style() != CombatStyle.ARCHER) return;
        if (!loggedFallbackCast && style().caster()) {
            loggedFallbackCast = true;
            LivingAdventurers.LOGGER.warn("[LA-SPELLS] performRangedAttack FALLBACK bolt [{} {} id={}]: realSpells={}, spellsReady={}, mobSpells={}, main={}, off={}, spellBook={}",
                    rank(), style(), getId(), realSpells, spellsReady, MobSpells.status(), getMainHandItem(), getOffhandItem(), spellBook);
        }
        switch (style()) {
            case ARCHER -> shootArrow(target);
            case PRIEST -> bolt(target, ParticleTypes.END_ROD, 3.0F + rank().ordinal() * 1.4F, true, false);
            case DARK_MAGE -> bolt(target, ParticleTypes.SOUL_FIRE_FLAME, 3.5F + rank().ordinal() * 1.5F, false, true);
            case BARD -> bolt(target, ParticleTypes.NOTE, 2.0F + rank().ordinal() * 1.0F, false, false);
            case FIRE_MAGE -> elementBolt(target, "fire");
            case FROST_MAGE -> elementBolt(target, "frost");
            case ARCANE_MAGE, MAGE -> elementBolt(target, "arcane");
            case LIGHTNING_MAGE -> elementBolt(target, "lightning");
            case AIR_MAGE -> elementBolt(target, "air");
            case WATER_MAGE -> elementBolt(target, "water");
            case EARTH_MAGE -> elementBolt(target, "earth");
            default -> castSpell(target);
        }
    }

    private void elementBolt(LivingEntity target, String school) {
        swing(InteractionHand.MAIN_HAND);
        dev.livingadventurers.compat.spellengine.SpellEngineCompat.bolt(this, target, school, 3.5F + rank().ordinal() * 1.5F);
    }

    /** Priests burn the undead, dark mages drain life, bards mock their target. */
    private void bolt(LivingEntity target, net.minecraft.core.particles.ParticleOptions particle, float damage,
                      boolean holy, boolean drain) {
        swing(InteractionHand.MAIN_HAND);
        if (level() instanceof ServerLevel server) {
            Vec3 from = getEyePosition();
            Vec3 delta = target.getEyePosition().subtract(from);
            for (int i = 1; i <= 16; i++) {
                Vec3 p = from.add(delta.scale(i / 16.0));
                server.sendParticles(particle, p.x, p.y, p.z, 2, 0.06, 0.06, 0.06, 0.01);
            }
        }
        playSound(style() == CombatStyle.BARD ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.2F);
        if (holy && target.isInvertedHealAndHarm()) damage *= 1.6F;
        if (!target.hurt(damageSources().indirectMagic(this, this), damage)) return;
        if (drain) {
            heal(damage * 0.3F);
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WITHER, 60,
                    rank().atLeast(AdventurerRank.A) ? 1 : 0), this);
        }
        if (style() == CombatStyle.BARD) {
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 80, 0), this);
        }
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity entity) {
        boolean hit = super.doHurtTarget(entity);
        if (hit && style() == CombatStyle.ASSASSIN && entity instanceof LivingEntity target) {
            Vec3 look = target.getLookAngle().multiply(1, 0, 1).normalize();
            Vec3 toSelf = position().subtract(target.position()).multiply(1, 0, 1).normalize();
            if (look.dot(toSelf) < -0.2D) {
                target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6F);
                if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6D), target.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
            }
        }
        return hit;
    }

    private void shootArrow(LivingEntity target) {
        ItemStack bow = getMainHandItem();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), 1.0F, bow);
        double dx = target.getX() - getX();
        double dy = target.getY(0.33D) - arrow.getY();
        double dz = target.getZ() - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + flat * 0.2D, dz, 1.6F, Math.max(1.0F, 10.0F - rank().ordinal() * 1.3F));
        arrow.setBaseDamage(arrow.getBaseDamage() * RankSettings.get(rank()).damage());
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);
        level().addFreshEntity(arrow);
        swing(InteractionHand.MAIN_HAND);
    }

    private void castSpell(LivingEntity target) {
        swing(InteractionHand.MAIN_HAND);
        if (rank().atLeast(AdventurerRank.A) && getHealth() < getMaxHealth() * 0.7F && random.nextInt(5) == 0) {
            heal(getMaxHealth() * 0.08F);
            drinkEffects();
            return;
        }
        if (SpellEngineCompat.tryCast(this, target, rank())) return;

        // Vanilla magic fallback.
        Vec3 aim = new Vec3(target.getX() - getX(), target.getY(0.5D) - getEyeY(), target.getZ() - getZ());
        if (random.nextBoolean() && rank().atLeast(AdventurerRank.C)) {
            SmallFireball fireball = new SmallFireball(level(), this, aim.normalize());
            fireball.setPos(getX(), getEyeY() - 0.1D, getZ());
            level().addFreshEntity(fireball);
            playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 1.0F);
        } else {
            ThrownPotion potion = new ThrownPotion(level(), this);
            var effect = target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) || random.nextInt(3) > 0
                    ? (target.isInvertedHealAndHarm() ? Potions.HEALING : Potions.HARMING)
                    : Potions.SLOWNESS;
            potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, effect));
            double flat = Math.sqrt(aim.x * aim.x + aim.z * aim.z);
            potion.shoot(aim.x, aim.y + flat * 0.2D, aim.z, 0.9F, 4.0F);
            level().addFreshEntity(potion);
            playSound(SoundEvents.WITCH_THROW, 1.0F, 1.0F);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof AdventurerEntity other && (other == this || sameGroup(other))) return false;
        // Bosses cannot be burst down in one or two hits.
        if (rank().isBoss() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount = Math.min(amount, getMaxHealth() * 0.08F);
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker
                && !(attacker instanceof AdventurerEntity)
                && !(attacker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            alertAllies(attacker);
        }
        return hurt;
    }

    private void alertAllies(LivingEntity attacker) {
        stopTrading();
        double radius = Config.ALERT_RADIUS.get();
        for (AdventurerEntity ally : level().getEntitiesOfClass(AdventurerEntity.class,
                getBoundingBox().inflate(Math.max(radius, 48)),
                a -> a != this && a.isAlive() && (sameGroup(a) || a.distanceToSqr(this) <= radius * radius))) {
            if (ally.getTarget() == null) {
                ally.stopTrading();
                ally.setTarget(attacker);
            }
        }
    }

    @Override
    public boolean isAlliedTo(net.minecraft.world.entity.Entity other) {
        return other instanceof AdventurerEntity a && sameGroup(a) || super.isAlliedTo(other);
    }

    // ---- boss bar ----

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!synced) syncFromData();
        if (boss != null) boss.addViewer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (boss != null) boss.removeViewer(player);
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        String name = rank().isBoss() ? "entities/adventurer_boss"
                : rank().atLeast(AdventurerRank.A) ? "entities/adventurer_veteran" : "entities/adventurer";
        return ResourceKey.create(Registries.LOOT_TABLE, LivingAdventurers.id(name));
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.livingadventurers.adventurer.titled", rank().name(),
                Component.translatable("style.livingadventurers." + style().getSerializedName()))
                .withStyle(rank().color());
    }

    // ---- interaction and trading ----

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive() || getTarget() == player) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer serverPlayer && tradingPlayer == null && getTarget() == null) {
            if (dev.livingadventurers.guild.JourneyManager.onSquadTalk(serverPlayer, this)) return InteractionResult.sidedSuccess(level().isClientSide);
            dev.livingadventurers.guild.QuestManager.onTalk(serverPlayer, this);
            DialogManager.openRoot(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void startTrading(ServerPlayer player) {
        if (tradingPlayer != null || getTarget() != null || getOffers().isEmpty()) return;
        AdventurerTrades.applyDiscount(getOffers(), dev.livingadventurers.guild.QuestManager.rankData(player).rank());
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
    }

    /** Keeps the adventurer standing still while a dialogue with it is open. */
    public void setConversationPartner(ServerPlayer player) {
        conversationPartner = player;
    }

    @Nullable
    private ServerPlayer activeConversationPartner() {
        if (conversationPartner != null && !(conversationPartner.containerMenu instanceof DialogMenu menu
                && menu.page().entityId() == getId())) {
            conversationPartner = null;
        }
        return conversationPartner;
    }

    private void stopTrading() {
        ServerPlayer talking = activeConversationPartner();
        if (talking != null) talking.closeContainer();
        conversationPartner = null;
        if (tradingPlayer instanceof ServerPlayer serverPlayer) serverPlayer.closeContainer();
        tradingPlayer = null;
    }

    @Override
    public void die(DamageSource source) {
        stopTrading();
        super.die(source);
        if (boss != null) boss.discard();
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
        if (offers == null || level().getGameTime() - offersCreatedAt > 24000L) {
            offers = AdventurerTrades.create(rank(), random);
            offersCreatedAt = level().getGameTime();
        }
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
        if (tradingPlayer instanceof ServerPlayer trader) dev.livingadventurers.guild.QuestManager.onTrade(trader);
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

    // ---- persistence ----

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Initialized", initialized);
        tag.putInt("Skin", skin());
        tag.putInt("PotionCharges", potionCharges);
        if (!spellBook.isEmpty()) tag.put("SpellBook", spellBook.save(registryAccess()));
        if (hasRestriction()) tag.putLong("Home", getRestrictCenter().asLong());
        if (offers != null) {
            MerchantOffers.CODEC.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), offers)
                    .result().ifPresent(encoded -> tag.put("Offers", encoded));
            tag.putLong("OffersTime", offersCreatedAt);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        initialized = tag.getBoolean("Initialized");
        entityData.set(SKIN, tag.getInt("Skin"));
        if (tag.contains("PotionCharges")) potionCharges = tag.getInt("PotionCharges");
        if (tag.contains("SpellBook")) spellBook = ItemStack.parse(registryAccess(), tag.get("SpellBook")).orElse(ItemStack.EMPTY);
        if (tag.contains("Home")) restrictTo(BlockPos.of(tag.getLong("Home")), 14);
        if (tag.contains("Offers")) {
            MerchantOffers.CODEC.parse(registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("Offers"))
                    .result().ifPresent(decoded -> offers = decoded);
            offersCreatedAt = tag.getLong("OffersTime");
        }
        synced = false;
    }
}
