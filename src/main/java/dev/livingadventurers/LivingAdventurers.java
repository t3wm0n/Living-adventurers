package dev.livingadventurers;

import com.mojang.logging.LogUtils;
import dev.livingadventurers.command.AdventurerCommand;
import dev.livingadventurers.core.DataReloaders;
import dev.livingadventurers.entity.AdventurerEntity;
import dev.livingadventurers.entity.GuildmasterEntity;
import dev.livingadventurers.gear.GearScanner;
import dev.livingadventurers.explore.ExploreManager;
import dev.livingadventurers.guild.JourneyManager;
import dev.livingadventurers.guild.QuestManager;
import dev.livingadventurers.item.MagestoneDrops;
import dev.livingadventurers.world.CampChest;
import dev.livingadventurers.world.WorldTicker;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(LivingAdventurers.MOD_ID)
public class LivingAdventurers {
    public static final String MOD_ID = "livingadventurers";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LivingAdventurers(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        modBus.addListener(this::registerAttributes);
        modBus.addListener((net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent e) -> {
            e.register(ModRegistry.STORM_WOLF.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, l, r, pos, rnd) -> rnd.nextInt(3) == 0 && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, l, r, pos, rnd),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.FLAME_PHOENIX.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, l, r, pos, rnd) -> rnd.nextInt(3) == 0 && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, l, r, pos, rnd),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.FROST_BEAR.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, l, r, pos, rnd) -> rnd.nextInt(3) == 0 && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, l, r, pos, rnd),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.SOUL_STAG.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, l, r, pos, rnd) -> rnd.nextInt(3) == 0 && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, l, r, pos, rnd),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.ARCANE_FOX.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, l, r, pos, rnd) -> rnd.nextInt(3) == 0 && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, l, r, pos, rnd),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.MIMIC.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    dev.livingadventurers.mob.MimicEntity::canSpawn,
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
            e.register(ModRegistry.MAD_ADVENTURER.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.world.entity.monster.Monster::checkMonsterSpawnRules,
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });

        NeoForge.EVENT_BUS.addListener(DataReloaders::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> GearScanner.scan());
        NeoForge.EVENT_BUS.addListener(AdventurerCommand::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(QuestManager::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(QuestManager::onTotem);
        NeoForge.EVENT_BUS.addListener(MagestoneDrops::onDrops);
        NeoForge.EVENT_BUS.addListener(MagestoneDrops::onFinalizeSpawn);
        NeoForge.EVENT_BUS.addListener(WorldTicker::onServerTick);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.entity.HostilityHandler::onJoin);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.EternalEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.EternalToolEvents::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.CharmItem::onTick);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.CharmItem::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.CharmItem::onKill);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.CharmItem::onFall);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.EternalToolEvents::onDrops);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.curse.CurseEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.curse.CurseEvents::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.curse.CurseEvents::onXp);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.curse.CurseEvents::onShieldBlock);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.alchemy.GrannyBrew::onItemTick);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.alchemy.GrannyBrew::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.alchemy.GrannyEffects::onApplicable);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.alchemy.GrannyEffects::onDamage);
        dev.livingadventurers.dungeon.DungeonProtection.register();
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.dungeon.BoneDemonEntity::onProjectileImpact);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.bone.BoneEvents::onDamage);
        NeoForge.EVENT_BUS.addListener(dev.livingadventurers.item.bone.BoneEvents::onShieldBlock);
        NeoForge.EVENT_BUS.addListener(CampChest::onOpen);
        NeoForge.EVENT_BUS.addListener(CampChest::onClose);
        NeoForge.EVENT_BUS.addListener(CampChest::onBreak);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % 20 == 0) {
                JourneyManager.tick(e.getServer());
                QuestManager.tick(e.getServer());
                ExploreManager.tick(e.getServer());
                dev.livingadventurers.alchemy.GrannyBrew.tick(e.getServer());
                dev.livingadventurers.dungeon.DungeonManager.tick(e.getServer());
            }
        });
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModRegistry.ADVENTURER.get(), AdventurerEntity.createAttributes().build());
        event.put(ModRegistry.GUILDMASTER.get(), GuildmasterEntity.createAttributes().build());
        event.put(ModRegistry.STORM_WOLF.get(), dev.livingadventurers.mob.elemental.StormWolfEntity.createAttributes().build());
        event.put(ModRegistry.FLAME_PHOENIX.get(), dev.livingadventurers.mob.elemental.FlamePhoenixEntity.createAttributes().build());
        event.put(ModRegistry.FROST_BEAR.get(), dev.livingadventurers.mob.elemental.FrostBearEntity.createAttributes().build());
        event.put(ModRegistry.SOUL_STAG.get(), dev.livingadventurers.mob.elemental.SoulStagEntity.createAttributes().build());
        event.put(ModRegistry.ARCANE_FOX.get(), dev.livingadventurers.mob.elemental.ArcaneFoxEntity.createAttributes().build());
        event.put(ModRegistry.SKELETON_WARRIOR.get(), dev.livingadventurers.mob.SkeletonWarriorEntity.createAttributes().build());
        event.put(ModRegistry.SKELETON_MAGE.get(), dev.livingadventurers.mob.SkeletonMageEntity.createAttributes().build());
        event.put(ModRegistry.MIMIC.get(), dev.livingadventurers.mob.MimicEntity.createAttributes().build());
        event.put(ModRegistry.MAD_ADVENTURER.get(), dev.livingadventurers.mob.MadAdventurerEntity.createAttributes().build());
        event.put(ModRegistry.KEEPER.get(), dev.livingadventurers.dungeon.KeeperEntity.createAttributes().build());
        event.put(ModRegistry.BABA_YAGA_HUT.get(), dev.livingadventurers.dungeon.BabaYagaHutEntity.createAttributes().build());
        event.put(ModRegistry.ABYSSAL_CORE_SLIME.get(), dev.livingadventurers.dungeon.AbyssalCoreSlimeEntity.createAttributes().build());
        event.put(ModRegistry.ABYSSAL_CORE.get(), dev.livingadventurers.dungeon.AbyssalCoreEntity.createAttributes().build());
        event.put(ModRegistry.COSMIC_HUNTER.get(), dev.livingadventurers.mob.CosmicHunterEntity.createAttributes().build());
        event.put(ModRegistry.BONE_DEMON.get(), dev.livingadventurers.dungeon.BoneDemonEntity.createAttributes().build());
        event.put(ModRegistry.GUILD_TRADER.get(), GuildmasterEntity.createAttributes().build());
    }
}
