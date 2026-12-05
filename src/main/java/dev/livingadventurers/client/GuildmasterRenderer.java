package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.entity.GuildmasterEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class GuildmasterRenderer extends HumanoidMobRenderer<GuildmasterEntity, PlayerModel<GuildmasterEntity>> {
    private static final ResourceLocation SKIN = LivingAdventurers.id("textures/entity/guildmaster.png");

    private static final ResourceLocation TRADER_SKIN = LivingAdventurers.id("textures/entity/guild_trader.png");

    private static final ResourceLocation SMITH_SKIN = LivingAdventurers.id("textures/entity/staff_smith.png");
    private static final ResourceLocation ALCHEMIST_SKIN = LivingAdventurers.id("textures/entity/staff_alchemist.png");
    private static final ResourceLocation SCHOLAR_SKIN = LivingAdventurers.id("textures/entity/staff_scholar.png");

    public GuildmasterRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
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
