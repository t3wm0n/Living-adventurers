package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = LivingAdventurers.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistry.CORE_FURNACE_BE.get(), CoreFurnaceRenderer::new);
        event.registerBlockEntityRenderer(dev.livingadventurers.industry.IndustryRegistry.HAND_ROLLING_MILL_BE.get(), dev.livingadventurers.industry.client.HandRollingMillRenderer::new);
        event.registerEntityRenderer(ModRegistry.ADVENTURER.get(), AdventurerRenderer::new);
        event.registerEntityRenderer(ModRegistry.GUILDMASTER.get(), GuildmasterRenderer::new);
        event.registerEntityRenderer(ModRegistry.GUILD_TRADER.get(), GuildmasterRenderer::new);
        event.registerEntityRenderer(ModRegistry.KEEPER.get(), KeeperRenderer::new);
        event.registerEntityRenderer(ModRegistry.BABA_YAGA_HUT.get(), HutRenderer::new);
        event.registerEntityRenderer(ModRegistry.COSMIC_HUNTER.get(), CosmicHunterRenderer::new);
        event.registerEntityRenderer(ModRegistry.BONE_DEMON.get(), BoneDemonRenderer::new);
        event.registerEntityRenderer(ModRegistry.ABYSSAL_CORE_SLIME.get(), AbyssalSlimeRenderer::new);
        event.registerEntityRenderer(ModRegistry.ABYSSAL_CORE.get(), AbyssalSlimeRenderer.CoreHitboxRenderer::new);
        event.registerEntityRenderer(ModRegistry.BONE_SPIKE.get(), BoneSpikeRenderer::new);
        event.registerEntityRenderer(ModRegistry.WARD_CRYSTAL.get(), net.minecraft.client.renderer.entity.EndCrystalRenderer::new);
        event.registerEntityRenderer(ModRegistry.STORM_WOLF.get(), ctx -> new MobRenderers.Beast<>(ctx, "storm_wolf"));
        event.registerEntityRenderer(ModRegistry.FLAME_PHOENIX.get(), ctx -> new MobRenderers.Beast<>(ctx, "flame_phoenix"));
        event.registerEntityRenderer(ModRegistry.FROST_BEAR.get(), ctx -> new MobRenderers.Beast<>(ctx, "frost_bear"));
        event.registerEntityRenderer(ModRegistry.SOUL_STAG.get(), ctx -> new MobRenderers.Beast<>(ctx, "soul_stag"));
        event.registerEntityRenderer(ModRegistry.ARCANE_FOX.get(), ctx -> new MobRenderers.Beast<>(ctx, "arcane_fox"));
        event.registerEntityRenderer(ModRegistry.SKELETON_WARRIOR.get(), MobRenderers.SkeletonWarrior::new);
        event.registerEntityRenderer(ModRegistry.SKELETON_MAGE.get(), MobRenderers.SkeletonMage::new);
        event.registerEntityRenderer(ModRegistry.MIMIC.get(), MobRenderers.Mimic::new);
        event.registerEntityRenderer(ModRegistry.MAD_ADVENTURER.get(), MobRenderers.Mad::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GuildFolkModel.LAYER, GuildFolkModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
                renderer.addLayer(new BoneWingsLayer(renderer, event.getEntityModels()));
            }
        }
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.QUEST_BOARD_MENU.get(), QuestBoardScreen::new);
        event.register(ModRegistry.DIALOG_MENU.get(), RadialDialogScreen::new);
        event.register(ModRegistry.JOURNAL_MENU.get(), JournalScreen::new);
        event.register(ModRegistry.CORE_FURNACE_MENU.get(), CoreFurnaceScreen::new);
    }

    @SubscribeEvent
    public static void clientSetup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var shield : java.util.List.of(ModRegistry.SHIELD_OF_ATONEMENT, ModRegistry.CLEANSED_SHIELD)) {
                net.minecraft.client.renderer.item.ItemProperties.register(shield.get(),
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace("blocking"),
                        (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F);
            }
        });
    }

    private ClientSetup() {}
}

