package dev.livingadventurers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.entity.AdventurerEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.UseAnim;

public class AdventurerRenderer extends HumanoidMobRenderer<AdventurerEntity, GuildFolkModel<AdventurerEntity>> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[AdventurerEntity.SKIN_COUNT];

    static {
        for (int i = 0; i < SKINS.length; i++) {
            SKINS[i] = LivingAdventurers.id("textures/entity/guild/adventurer_" + i + ".png");
        }
    }

    public AdventurerRenderer(EntityRendererProvider.Context context) {
        super(context, new GuildFolkModel<>(context.bakeLayer(GuildFolkModel.LAYER)), 0.5F);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(AdventurerEntity entity) {
        return SKINS[entity.skin()];
    }

    @Override
    public void render(AdventurerEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int light) {
        HumanoidModel.ArmPose main = entity.getMainHandItem().isEmpty()
                ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        HumanoidModel.ArmPose off = entity.getOffhandItem().isEmpty()
                ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        if (entity.isUsingItem() && entity.getUseItem().getUseAnimation() == UseAnim.BLOCK) {
            off = HumanoidModel.ArmPose.BLOCK;
        }
        if (entity.isAggressive() && entity.getMainHandItem().getItem() instanceof BowItem) {
            main = HumanoidModel.ArmPose.BOW_AND_ARROW;
        } else if (entity.isAggressive() && entity.getMainHandItem().getItem() instanceof CrossbowItem) {
            main = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
        boolean rightHanded = entity.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
        model.configure(GuildFolkModel.Look.valueOf(entity.style().name()), entity.rank().ordinal());
        model.rightArmPose = rightHanded ? main : off;
        model.leftArmPose = rightHanded ? off : main;
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    protected boolean shouldShowName(AdventurerEntity entity) {
        return entityRenderDispatcher.distanceToSqr(entity) < 144.0D;
    }
}
