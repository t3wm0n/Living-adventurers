package dev.livingadventurers.industry.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.mojang.blaze3d.platform.InputConstants;
import dev.livingadventurers.industry.gear.GearEvents;
import dev.livingadventurers.industry.gear.IndustryNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = LivingAdventurers.MOD_ID, value = Dist.CLIENT)
public final class IndustryClient {
    public static final KeyMapping KEY_JETPACK_HOVER = new KeyMapping(
            "key.livingadventurers.jetpack_hover", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.livingadventurers");
    public static final KeyMapping KEY_JETPACK_DASH = new KeyMapping(
            "key.livingadventurers.jetpack_dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.livingadventurers");
    public static final KeyMapping KEY_PORTAL_DISMISS = new KeyMapping(
            "key.livingadventurers.portal_dismiss", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.livingadventurers");
    private static boolean lastThrustSent;

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_JETPACK_HOVER);
        event.register(KEY_JETPACK_DASH);
        event.register(KEY_PORTAL_DISMISS);
    }
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(IndustryRegistry.THERMAL_TURBINE_BE.get(), ThermalTurbineRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.ENERGY_CELL_BE.get(), EnergyCellRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.INDUCTION_MILL_BE.get(), InductionMillRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.FRAGMENTATOR_BE.get(), FragmentatorRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.POLYMERIZER_BE.get(), PolymerizerRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.ATOMIC_ASSEMBLER_BE.get(), AtomicAssemblerRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.REACTOR_CONTROLLER_BE.get(), SingularityReactorRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.REACTOR_POWER_PORT_BE.get(), ReactorPowerPortRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.TELEPORT_ANCHOR_BE.get(), TeleportAnchorRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.INDUCTION_PAD_BE.get(), InductionPadRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.INDUSTRIAL_SOLAR_BE.get(), IndustrialSolarRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.HELIO_CORE_BE.get(), HelioCollectorRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.ROTARY_EXCAVATOR_BE.get(), RotaryExcavatorRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.STRUCTURE_BUILDER_BE.get(), StructureBuilderRenderer::new);
        event.registerBlockEntityRenderer(IndustryRegistry.EXCAVATOR_POWER_PORT_BE.get(), ExcavatorPowerPortRenderer::new);
        event.registerEntityRenderer(IndustryRegistry.RIFT_PORTAL.get(), RiftPortalRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(IndustryRegistry.ENERGY_MACHINE_MENU.get(), EnergyMachineScreen::new);
        event.register(IndustryRegistry.ABYSSAL_GENERATOR_MENU.get(), AbyssalGeneratorScreen::new);
        event.register(IndustryRegistry.THERMAL_TURBINE_MENU.get(), ThermalTurbineScreen::new);
        event.register(IndustryRegistry.INDUCTION_MILL_MENU.get(), InductionMillScreen::new);
        event.register(IndustryRegistry.FRAGMENTATOR_MENU.get(), FragmentatorScreen::new);
        event.register(IndustryRegistry.BLUEPRINT_WORKBENCH_MENU.get(), BlueprintWorkbenchScreen::new);
        event.register(IndustryRegistry.POLYMERIZER_MENU.get(), PolymerizerScreen::new);
        event.register(IndustryRegistry.ATOMIC_ASSEMBLER_MENU.get(), AtomicAssemblerScreen::new);
        event.register(IndustryRegistry.REACTOR_CONTROLLER_MENU.get(), ReactorControllerScreen::new);
        event.register(IndustryRegistry.ROTARY_EXCAVATOR_MENU.get(), RotaryExcavatorScreen::new);
        event.register(IndustryRegistry.STRUCTURE_BUILDER_MENU.get(), StructureBuilderScreen::new);
        event.register(IndustryRegistry.TELEPORT_ANCHOR_MENU.get(), TeleportAnchorScreen::new);
        event.register(IndustryRegistry.PORTAL_MANIPULATOR_MENU.get(), PortalManipulatorScreen::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        NeoForge.EVENT_BUS.addListener(IndustryClient::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(IndustryClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(IndustryClient::onPortalLeftClickEmpty);
        NeoForge.EVENT_BUS.addListener(IndustryClient::onPortalLeftClickBlock);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        if (stack.is(IndustryRegistry.ORES.get("silver").asItem())
                || stack.is(IndustryRegistry.DEEPSLATE_ORES.get("silver").asItem())
                || stack.is(IndustryRegistry.RAW_ITEMS.get("silver").get())
                || stack.is(IndustryRegistry.ORES.get("nickel").asItem())
                || stack.is(IndustryRegistry.DEEPSLATE_ORES.get("nickel").asItem())
                || stack.is(IndustryRegistry.RAW_ITEMS.get("nickel").get())
                || stack.is(AbyssRegistry.CHROMITE_ORE_ITEM.get())
                || stack.is(AbyssRegistry.DEEPSLATE_CHROMITE_ORE_ITEM.get())
                || stack.is(AbyssRegistry.RAW_CHROMITE.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.standard")
                    .withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.ORES.get("cobalt").asItem())
                || stack.is(IndustryRegistry.DEEPSLATE_ORES.get("cobalt").asItem())
                || stack.is(IndustryRegistry.RAW_ITEMS.get("cobalt").get())
                || stack.is(IndustryRegistry.DUSTS.get("cobalt").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.core", 1500)
                    .withStyle(ChatFormatting.GOLD));
        } else if (stack.is(IndustryRegistry.ORES.get("tungsten").asItem())
                || stack.is(IndustryRegistry.DEEPSLATE_ORES.get("tungsten").asItem())
                || stack.is(IndustryRegistry.RAW_ITEMS.get("tungsten").get())
                || stack.is(IndustryRegistry.DUSTS.get("tungsten").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.volcano", 3400)
                    .withStyle(ChatFormatting.RED));
        } else if (stack.is(Items.IRON_INGOT)) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.steel")
                    .withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.COAL_DUST.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.graphite")
                    .withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.ALLOY_DUSTS.get("cermet").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.core", 2600)
                    .withStyle(ChatFormatting.GOLD));
        } else if (stack.is(IndustryRegistry.ALLOY_DUSTS.get("tungsten_copper").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.volcano", 3200)
                    .withStyle(ChatFormatting.RED));
        } else if (stack.is(IndustryRegistry.ALLOY_DUSTS.get("tungsten_carbide").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.volcano", 3500)
                    .withStyle(ChatFormatting.RED));
        } else if (stack.is(IndustryRegistry.ALLOY_DUSTS.get("high_entropy_alloy").get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.smelt_temp.volcano", 3600)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (stack.is(IndustryRegistry.FLUX_CONVEYOR_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.flux_conveyor")
                    .withStyle(ChatFormatting.AQUA));
        } else if (stack.is(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.furnace_crucible")
                    .withStyle(ChatFormatting.GOLD));
        } else if (stack.is(IndustryRegistry.ADDON_SPEED_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.speed").withStyle(ChatFormatting.YELLOW));
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.mount").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.ADDON_EFFICIENCY_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.efficiency").withStyle(ChatFormatting.GREEN));
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.mount").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.ADDON_CAPACITY_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.capacity").withStyle(ChatFormatting.AQUA));
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.mount").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.ADDON_RESONANCE_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.resonance").withStyle(ChatFormatting.LIGHT_PURPLE));
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.addon.mount").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.SINGULARITY_STABILIZER_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.reactor.stabilizer").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else if (stack.is(IndustryRegistry.REACTOR_POWER_PORT_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.reactor.power_port").withStyle(ChatFormatting.AQUA));
        } else if (stack.is(IndustryRegistry.GRAPHITE_BLOCK_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.reactor.graphite_block").withStyle(ChatFormatting.GRAY));
        } else if (stack.is(IndustryRegistry.GRAPHENE_BLOCK_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.livingadventurers.reactor.graphene_block").withStyle(ChatFormatting.AQUA));
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLoopSounds.tickClient(mc);
        if (mc.player == null || mc.screen != null) {
            if (lastThrustSent) {
                lastThrustSent = false;
                PacketDistributor.sendToServer(new IndustryNetwork.JetpackControlPayload(false, false, false));
            }
            return;
        }
        if (KEY_PORTAL_DISMISS.consumeClick()) {
            PacketDistributor.sendToServer(new IndustryNetwork.PortalDismissPayload(true));
        }
        boolean hasPack = GearEvents.hasJetpackEquipped(mc.player);
        boolean hoverPressed = KEY_JETPACK_HOVER.consumeClick();
        boolean dashPressed = KEY_JETPACK_DASH.consumeClick();
        if (!hasPack) {
            if (lastThrustSent) {
                lastThrustSent = false;
                PacketDistributor.sendToServer(new IndustryNetwork.JetpackControlPayload(false, false, false));
            }
            return;
        }
        boolean thrust = mc.options.keyJump.isDown() && !mc.player.isInWater();
        if (thrust != lastThrustSent || hoverPressed || dashPressed) {
            lastThrustSent = thrust;
            PacketDistributor.sendToServer(new IndustryNetwork.JetpackControlPayload(thrust, dashPressed, hoverPressed));
        }
    }

    private static void onPortalLeftClickEmpty(PlayerInteractEvent.LeftClickEmpty event) {
        if (event.getItemStack().is(IndustryRegistry.PORTAL_MANIPULATOR.get())) {
            PacketDistributor.sendToServer(new IndustryNetwork.PortalLeftClickPayload(event.getEntity().isShiftKeyDown()));
        }
    }

    private static void onPortalLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && event.getItemStack().is(IndustryRegistry.PORTAL_MANIPULATOR.get())) {
            PacketDistributor.sendToServer(new IndustryNetwork.PortalLeftClickPayload(event.getEntity().isShiftKeyDown()));
            event.setCanceled(true);
        }
    }

    private IndustryClient() {}
}
