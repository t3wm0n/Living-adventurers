package dev.livingadventurers.abyss.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = LivingAdventurers.MOD_ID, value = Dist.CLIENT)
public final class AbyssClient {
    private AbyssClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AbyssRegistry.ICHOR_CLOUD.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(AbyssRegistry.ETERNAL_CAULDRON_BE.get(), EternalCauldronRenderer::new);
        event.registerBlockEntityRenderer(AbyssRegistry.FLUX_BE.get(), FluxRenderer::new);
        event.registerBlockEntityRenderer(AbyssRegistry.PRESS_CONTROLLER_BE.get(), PressControllerRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(AbyssRegistry.PRESS_CONTROLLER_MENU.get(), PressControllerScreen::new);
    }
}

