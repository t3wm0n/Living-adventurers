package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.entity.GuildmasterEntity;


import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class GuildmasterRenderer extends HumanoidMobRenderer<GuildmasterEntity, GuildFolkModel<GuildmasterEntity>> {
    private static ResourceLocation tex(String name) {
        return LivingAdventurers.id("textures/entity/guild/" + name + ".png");
    }

    private static final ResourceLocation SKIN = tex("guildmaster");
    private static final ResourceLocation TRADER_SKIN = tex("trader");
    private static final ResourceLocation SMITH_SKIN = tex("smith");
    private static final ResourceLocation ALCHEMIST_SKIN = tex("alchemist");
    private static final ResourceLocation SCHOLAR_SKIN = tex("scholar");

    public GuildmasterRenderer(EntityRendererProvider.Context context) {
        super(context, new GuildFolkModel<>(context.bakeLayer(GuildFolkModel.LAYER)), 0.5F);
        addLayer(new net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer<>(this,
                new net.minecraft.client.model.HumanoidModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_INNER_ARMOR)),
                new net.minecraft.client.model.HumanoidModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public void render(GuildmasterEntity entity, float yaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        GuildFolkModel.Look look = GuildFolkModel.Look.GUILDMASTER;
        if (entity instanceof dev.livingadventurers.entity.GuildTraderEntity staff) {
            look = switch (staff.role()) {
                case SMITH -> GuildFolkModel.Look.SMITH;
                case ALCHEMIST -> GuildFolkModel.Look.ALCHEMIST;
                case SCHOLAR -> GuildFolkModel.Look.SCHOLAR;
                default -> GuildFolkModel.Look.TRADER;
            };
        }
        model.configure(look, -1);
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(GuildmasterEntity entity) {
        if (!(entity instanceof dev.livingadventurers.entity.GuildTraderEntity staff)) return SKIN;
        return switch (staff.role()) {
            case SMITH -> SMITH_SKIN;
            case ALCHEMIST -> ALCHEMIST_SKIN;
            case SCHOLAR -> SCHOLAR_SKIN;
            default -> TRADER_SKIN;
        };
    }
}
