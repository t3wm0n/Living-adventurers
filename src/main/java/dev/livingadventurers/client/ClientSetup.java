package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = LivingAdventurers.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.ADVENTURER.get(), AdventurerRenderer::new);
        event.registerEntityRenderer(ModRegistry.GUILDMASTER.get(), GuildmasterRenderer::new);
        event.registerEntityRenderer(ModRegistry.GUILD_TRADER.get(), GuildmasterRenderer::new);
        event.registerEntityRenderer(ModRegistry.KEEPER.get(), KeeperRenderer::new);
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
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistry.QUEST_BOARD_MENU.get(), QuestBoardScreen::new);
        event.register(ModRegistry.DIALOG_MENU.get(), RadialDialogScreen::new);
        event.register(ModRegistry.JOURNAL_MENU.get(), JournalScreen::new);
    }

    private ClientSetup() {}
}
