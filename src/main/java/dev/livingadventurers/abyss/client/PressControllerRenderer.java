package dev.livingadventurers.abyss.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.abyss.AbyssalFluxBlock;
import dev.livingadventurers.abyss.AbyssalFluxBlockEntity;
import dev.livingadventurers.abyss.PressBatteryBlock;
import dev.livingadventurers.abyss.PressControllerBlock;
import dev.livingadventurers.abyss.PressPedestalBlockEntity;
import net.minecraft.client.gui.Font;
import dev.livingadventurers.abyss.PressControllerBlockEntity;
import dev.livingadventurers.abyss.PressStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Renders the assembled 3x5x3 Vacuum Press as one sculpted dark-teal & antique-brass industrial monolith
 * (matching the Core Furnace monolith style with strict 1:1 pixel-accurate tiled UVs — zero texture stretching),
 * plus the animated telescoping claws, moving Abyssal Flux cells, and Flux Conveyor distributor hub.
 */
public class PressControllerRenderer implements BlockEntityRenderer<PressControllerBlockEntity> {
    private static final ResourceLocation PLATE = LivingAdventurers.id("block/press_mono_plate");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/press_mono_trim");
    private static final ResourceLocation DECK = LivingAdventurers.id("block/press_mono_deck");
    private static final ResourceLocation GLOW = LivingAdventurers.id("block/press_mono_glow");
    private static final ResourceLocation PEDESTAL_TOP = LivingAdventurers.id("block/press_pedestal_top");
    private static final ResourceLocation CTRL_IDLE = LivingAdventurers.id("block/press_controller");
    private static final ResourceLocation CTRL_ACTIVE = LivingAdventurers.id("block/press_controller_active");
    private static final ResourceLocation[] BATTERY = {
            LivingAdventurers.id("block/press_battery_0"),
            LivingAdventurers.id("block/press_battery_1"),
            LivingAdventurers.id("block/press_battery_2"),
            LivingAdventurers.id("block/press_battery_3"),
            LivingAdventurers.id("block/press_battery_4")
    };
    private static final ResourceLocation CASING = LivingAdventurers.id("block/press_casing");
    private static final ResourceLocation CHROME = LivingAdventurers.id("block/chrome_block");
    private static final ResourceLocation FLUX = LivingAdventurers.id("block/abyssal_flux");
    private static final ResourceLocation FLUX_DEPLETED = LivingAdventurers.id("block/abyssal_flux_depleted");

    public PressControllerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(PressControllerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(3.5, 5.5, 3.5);
    }

    private static float smoothstep(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    private static int faceLight(Level level, BlockPos sample, boolean boost, int minBlockLight) {
        int packed = LevelRenderer.getLightColor(level, sample);
        if (!boost) return packed;
        return LightTexture.pack(Math.max(LightTexture.block(packed), minBlockLight), LightTexture.sky(packed));
    }

    @Override
    public void render(PressControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockPos origin = be.getBlockPos();
        PressStructure.Layout layout = be.clientLayout();
        if (layout == null) layout = PressStructure.find(level, origin);

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite casingSprite = atlas.apply(CASING);
        TextureAtlasSprite chromeSprite = atlas.apply(CHROME);

        // 1. Unified 3x5x3 sculpted monolith frame whenever the Vacuum Press is formed
        boolean active = be.running() || (be.getBlockState().hasProperty(PressControllerBlock.ACTIVE)
                && be.getBlockState().getValue(PressControllerBlock.ACTIVE));
        if (layout != null && be.getBlockState().hasProperty(PressControllerBlock.FORMED)
                && be.getBlockState().getValue(PressControllerBlock.FORMED)) {
            renderMonolith(level, origin, layout, active, level.getGameTime() + partialTick, poseStack, buffer);
        }

        // 2. Idle parked claws OR animated pressing claws + moving fluxes
        if (!be.running()) {
            if (layout == null) return;
            VertexConsumer solid = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
            for (BlockPos fluxPos : layout.fluxes()) {
                int packed = LevelRenderer.getLightColor(level, fluxPos);
                float fx = fluxPos.getX() - origin.getX();
                float fy = fluxPos.getY() - origin.getY();
                float fz = fluxPos.getZ() - origin.getZ();
                drawClaw(poseStack.last(), solid, chromeSprite, casingSprite, fx + 0.5F, fy + 0.5F, fz + 0.5F, 0.0F, 0.0F, 0.0F, packed);
            }
            // Floating center block stack count badge when Pedestal holds buffered blocks
            if (!level.getBlockState(layout.center()).isAir()
                    && level.getBlockEntity(layout.pedestal()) instanceof PressPedestalBlockEntity pedBe) {
                int totalCenter = pedBe.totalCenterCount(level.getBlockState(layout.center()).getBlock());
                if (totalCenter > 1) {
                    Minecraft mc = Minecraft.getInstance();
                    String label = "x" + totalCenter;
                    poseStack.pushPose();
                    poseStack.translate(layout.center().getX() + 0.5 - origin.getX(),
                            layout.center().getY() + 1.25 - origin.getY(),
                            layout.center().getZ() + 0.5 - origin.getZ());
                    poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                    poseStack.scale(0.025F, -0.025F, 0.025F);
                    Font font = mc.font;
                    font.drawInBatch(label, -font.width(label) / 2.0F, 0, 0xFF7BFFBE, false,
                            poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0x80000000, LightTexture.FULL_BRIGHT);
                    poseStack.popPose();
                }
            }
            return;
        }

        List<BlockPos> fluxes = be.fluxes();
        if (fluxes.isEmpty()) return;
        BlockPos center = be.centerPos();
        int craftTick = Math.max(1, be.craftTick());
        float t = Math.min(be.total(), be.progress() + partialTick);

        float drop;
        float inward;
        float clamp;
        if (t < PressControllerBlockEntity.DESCENT_TICKS) {
            drop = 2.0F * smoothstep(t / PressControllerBlockEntity.DESCENT_TICKS);
            inward = 0.0F;
            clamp = 0.0F;
        } else if (t < craftTick) {
            drop = 2.0F;
            float sq = smoothstep((t - PressControllerBlockEntity.DESCENT_TICKS) / PressControllerBlockEntity.SQUEEZE_IN_TICKS);
            float pulse = t > PressControllerBlockEntity.DESCENT_TICKS + PressControllerBlockEntity.SQUEEZE_IN_TICKS
                    ? Mth.sin(t * 2.2F) * 0.025F : 0.0F;
            inward = 0.48F * sq + pulse;
            clamp = sq;
        } else if (t < craftTick + PressControllerBlockEntity.RELEASE_TICKS) {
            drop = 2.0F;
            float rel = 1.0F - smoothstep((t - craftTick) / PressControllerBlockEntity.RELEASE_TICKS);
            inward = 0.48F * rel;
            clamp = rel;
        } else {
            float up = 1.0F - smoothstep((t - craftTick - PressControllerBlockEntity.RELEASE_TICKS) / PressControllerBlockEntity.ASCENT_TICKS);
            drop = 2.0F * up;
            inward = 0.0F;
            clamp = 0.0F;
        }

        float time = level.getGameTime() + partialTick;
        TextureAtlasSprite fluxSprite = atlas.apply(FLUX);
        TextureAtlasSprite depletedSprite = atlas.apply(FLUX_DEPLETED);

        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        for (BlockPos fluxPos : fluxes) {
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            BlockPos samplePos = BlockPos.containing(origin.getX() + cx, origin.getY() + cy, origin.getZ() + cz);
            int packed = LevelRenderer.getLightColor(level, samplePos);
            drawShaftAndClaw(poseStack.last(), solid, chromeSprite, casingSprite, fx + 0.5F, fy + 0.5F, fz + 0.5F,
                    cx, cy, cz, dirX, dirZ, drop, inward, clamp, packed);
        }

        for (BlockPos fluxPos : fluxes) {
            if (!(level.getBlockEntity(fluxPos) instanceof AbyssalFluxBlockEntity fluxBe)) continue;
            ItemStack stack = fluxBe.stored();
            if (stack.isEmpty()) continue;
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            poseStack.pushPose();
            poseStack.translate(cx, cy + Math.sin(time / 10.0) * 0.05, cz);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 3.0F));
            poseStack.scale(0.55F, 0.55F, 0.55F);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, poseStack, buffer, level, 0);
            poseStack.popPose();
        }

        VertexConsumer translucent = buffer.getBuffer(RenderType.translucent());
        for (BlockPos fluxPos : fluxes) {
            BlockState state = level.getBlockState(fluxPos);
            boolean charged = !state.is(AbyssRegistry.ABYSSAL_FLUX.get()) || state.getValue(AbyssalFluxBlock.CHARGES) > 0;
            float fx = fluxPos.getX() - origin.getX();
            float fy = fluxPos.getY() - origin.getY();
            float fz = fluxPos.getZ() - origin.getZ();
            float dirX = Integer.signum(center.getX() - fluxPos.getX());
            float dirZ = Integer.signum(center.getZ() - fluxPos.getZ());
            float cx = fx + 0.5F + dirX * inward;
            float cy = fy + 0.5F - drop;
            float cz = fz + 0.5F + dirZ * inward;
            float halfX = (dirX != 0 ? 0.48F - 0.14F * clamp : 0.48F + 0.03F * clamp);
            float halfY = 0.48F + 0.03F * clamp;
            float halfZ = (dirZ != 0 ? 0.48F - 0.14F * clamp : 0.48F + 0.03F * clamp);
            int cubeLight = charged ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, fluxPos);
            drawUnitBox(poseStack.last(), translucent, charged ? fluxSprite : depletedSprite,
                    cx - halfX, cy - halfY, cz - halfZ, cx + halfX, cy + halfY, cz + halfZ,
                    255, 255, 255, 220, cubeLight);
        }
    }

    private void renderMonolith(Level level, BlockPos origin, PressStructure.Layout layout,
                                boolean active, float time, PoseStack poseStack, MultiBufferSource buffer) {
        BlockPos ped = layout.pedestal();
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite plate = atlas.apply(PLATE);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        TextureAtlasSprite deck = atlas.apply(DECK);
        TextureAtlasSprite glow = atlas.apply(GLOW);
        TextureAtlasSprite pedTop = atlas.apply(PEDESTAL_TOP);
        TextureAtlasSprite ctrlSprite = atlas.apply(active ? CTRL_ACTIVE : CTRL_IDLE);

        BlockState batState = level.getBlockState(layout.battery());
        int batLvl = batState.hasProperty(PressBatteryBlock.CHARGE_LEVEL) ? batState.getValue(PressBatteryBlock.CHARGE_LEVEL) : 0;
        TextureAtlasSprite batSprite = atlas.apply(BATTERY[Mth.clamp(batLvl, 0, 4)]);

        // Per-face lighting sampled just outside the 3x5x3 monolith
        int topL = faceLight(level, ped.above(5), false, 0);
        int botL = faceLight(level, ped.below(), false, 0);
        int southL = faceLight(level, ped.offset(0, 2, 2), active, 10);
        int northL = faceLight(level, ped.offset(0, 2, -2), active, 10);
        int eastL = faceLight(level, ped.offset(2, 2, 0), active, 10);
        int westL = faceLight(level, ped.offset(-2, 2, 0), active, 10);
        int[] lights = {topL, botL, southL, northL, eastL, westL};
        int[] fullBright = {LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
                LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT};

        float pulse = active ? (0.88F + 0.12F * Mth.sin(time * 0.22F)) : (0.72F + 0.12F * Mth.sin(time * 0.08F));
        int gr = Math.round(220 * pulse);
        int gg = Math.round(255 * Math.min(1.0F, pulse + 0.1F));
        int gb = Math.round(238 * pulse);

        poseStack.pushPose();
        poseStack.translate(ped.getX() + 0.5 - origin.getX(), ped.getY() - origin.getY(), ped.getZ() + 0.5 - origin.getZ());
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 1. Heavy 3x3 Base Plinth & Deck (y = 0.0 .. 1.0)
        tiledBox(pose, vc, trim,  -1.50F, 0.002F, -1.50F,  1.50F, 0.18F,  1.50F, lights, 240, 240, 245);
        tiledBox(pose, vc, plate, -1.46F, 0.18F,  -1.46F,  1.46F, 0.90F,  1.46F, lights, 245, 245, 250);
        tiledBox(pose, vc, deck,  -1.44F, 0.90F,  -1.44F,  1.44F, 0.996F, 1.44F, lights, 245, 245, 250);
        // Brass upper rim around the 3x3 base deck
        tiledBox(pose, vc, trim, -1.50F, 0.88F,  1.38F,  1.50F, 1.00F,  1.50F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim, -1.50F, 0.88F, -1.50F,  1.50F, 1.00F, -1.38F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim,  1.38F, 0.88F, -1.38F,  1.50F, 1.00F,  1.38F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim, -1.50F, 0.88F, -1.38F, -1.38F, 1.00F,  1.38F, lights, 255, 255, 255);
        // Glowing abyssal conduit strips embedded into the 4 sides of the base plinth
        tiledBox(pose, vc, glow, -0.85F, 0.44F,  1.45F,  0.85F, 0.62F,  1.48F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow, -0.85F, 0.44F, -1.48F,  0.85F, 0.62F, -1.45F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow,  1.45F, 0.44F, -0.85F,  1.48F, 0.62F,  0.85F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow, -1.48F, 0.44F, -0.85F, -1.45F, 0.62F,  0.85F, fullBright, gr, gg, gb);

        // Central Receiving Pedestal pad (y = 0.94 .. 1.002) with animated pedestal top rune
        tiledBox(pose, vc, trim, -0.56F, 0.94F, -0.56F, 0.56F, 1.001F, 0.56F, lights, 255, 255, 255);
        quadSingle(pose, vc, pedTop, -0.48F, 1.003F, -0.48F, -0.48F, 1.003F, 0.48F,
                0.48F, 1.003F, 0.48F, 0.48F, 1.003F, -0.48F, 0, 1, 0, LightTexture.FULL_BRIGHT, 255, 255, 255);

        // 2. Four Heavy Corner Columns (y = 1.0 .. 4.0) with integrated Controller & Battery bays
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float cx = sx;
                float cz = sz;
                BlockPos cornerY1 = ped.offset(sx, 1, sz);
                boolean isCtrl = cornerY1.equals(layout.controller());
                boolean isBat = cornerY1.equals(layout.battery());

                // Main sculpted column core
                tiledBox(pose, vc, plate, cx - 0.43F, 1.00F, cz - 0.43F, cx + 0.43F, 4.00F, cz + 0.43F, lights, 240, 240, 245);

                // Vertical brass corner ribs on the outer edges of the column
                float ox = cx + sx * 0.43F;
                float oz = cz + sz * 0.43F;
                tiledBox(pose, vc, trim, Math.min(ox, cx + sx * 0.49F), 1.00F, Math.min(oz, cz + sz * 0.49F),
                        Math.max(ox, cx + sx * 0.49F), 4.00F, Math.max(oz, cz + sz * 0.49F), lights, 255, 255, 255);

                // Horizontal brass clamping collars at y = 1.00, 1.94, 2.94, 3.86
                for (float cy0 : new float[]{1.00F, 1.94F, 2.94F, 3.86F}) {
                    tiledBox(pose, vc, trim, cx - 0.49F, cy0, cz - 0.49F, cx + 0.49F, cy0 + 0.14F, cz + 0.49F, lights, 255, 255, 255);
                }

                // Specialized y = 1 corner bay (Controller console / Battery gauge / Conduit inlay)
                if (isCtrl || isBat) {
                    TextureAtlasSprite faceSprite = isCtrl ? ctrlSprite : batSprite;
                    int faceL = (isCtrl && active) || (isBat && batLvl > 0) ? LightTexture.FULL_BRIGHT : lights[2];
                    // Sculpted brass bezel around the y = 1 bay
                    tiledBox(pose, vc, trim, cx - 0.47F, 1.14F, cz - 0.47F, cx + 0.47F, 1.94F, cz + 0.47F, lights, 245, 245, 250);
                    // Crisp 1:1 emblem panels on the two outer faces of this corner
                    float py0 = 1.20F, py1 = 1.88F;
                    float xOut = cx + sx * 0.475F;
                    float zOut = cz + sz * 0.475F;
                    if (sz > 0) {
                        quadSingle(pose, vc, faceSprite, cx - 0.34F, py1, zOut, cx - 0.34F, py0, zOut,
                                cx + 0.34F, py0, zOut, cx + 0.34F, py1, zOut, 0, 0, 1, faceL, 255, 255, 255);
                    } else {
                        quadSingle(pose, vc, faceSprite, cx + 0.34F, py1, zOut, cx + 0.34F, py0, zOut,
                                cx - 0.34F, py0, zOut, cx - 0.34F, py1, zOut, 0, 0, -1, faceL, 255, 255, 255);
                    }
                    if (sx > 0) {
                        quadSingle(pose, vc, faceSprite, xOut, py1, cz + 0.34F, xOut, py0, cz + 0.34F,
                                xOut, py0, cz - 0.34F, xOut, py1, cz - 0.34F, 1, 0, 0, faceL, 255, 255, 255);
                    } else {
                        quadSingle(pose, vc, faceSprite, xOut, py1, cz - 0.34F, xOut, py0, cz - 0.34F,
                                xOut, py0, cz + 0.34F, xOut, py1, cz + 0.34F, -1, 0, 0, faceL, 255, 255, 255);
                    }
                } else {
                    // Glowing vertical abyssal conduit rib inlaid into plain casing pillars
                    float vx0 = cx + sx * 0.42F, vx1 = cx + sx * 0.455F;
                    float vz0 = cz + sz * 0.42F, vz1 = cz + sz * 0.455F;
                    tiledBox(pose, vc, glow, cx - 0.08F, 1.22F, Math.min(vz0, vz1), cx + 0.08F, 2.86F, Math.max(vz0, vz1), fullBright, gr, gg, gb);
                    tiledBox(pose, vc, glow, Math.min(vx0, vx1), 1.22F, cz - 0.08F, Math.max(vx0, vx1), 2.86F, cz + 0.08F, fullBright, gr, gg, gb);
                }
            }
        }

        // 3. Center y = 3 Hub (standard hydraulic core OR glowing Flux Conveyor distributor)
        if (layout.conveyor()) {
            tiledBox(pose, vc, plate, -0.44F, 3.04F, -0.44F, 0.44F, 4.00F, 0.44F, lights, 240, 245, 250);
            tiledBox(pose, vc, trim,  -0.48F, 3.00F, -0.48F, 0.48F, 3.12F, 0.48F, lights, 255, 255, 255);
            tiledBox(pose, vc, trim,  -0.48F, 3.88F, -0.48F, 0.48F, 4.00F, 0.48F, lights, 255, 255, 255);
            // 4 glowing emerald flux distribution nozzles connecting to all 4 Abyssal Flux cells
            tiledBox(pose, vc, glow, -0.52F, 3.38F, -0.14F,  0.52F, 3.66F,  0.14F, fullBright, gr, gg, gb);
            tiledBox(pose, vc, glow, -0.14F, 3.38F, -0.52F,  0.14F, 3.66F,  0.52F, fullBright, gr, gg, gb);
            tiledBox(pose, vc, glow, -0.22F, 2.98F, -0.22F,  0.22F, 3.02F,  0.22F, fullBright, gr, gg, gb);
        } else {
            tiledBox(pose, vc, plate, -0.42F, 3.04F, -0.42F, 0.42F, 4.00F, 0.42F, lights, 235, 240, 245);
            tiledBox(pose, vc, trim,  -0.46F, 3.02F, -0.46F, 0.46F, 3.14F, 0.46F, lights, 250, 250, 255);
        }

        // 4. Heavy 3x3 Top Crown Cap & Cornice (y = 4.0 .. 5.0)
        tiledBox(pose, vc, trim,  -1.50F, 4.00F, -1.50F, 1.50F, 4.14F, 1.50F, lights, 250, 250, 255);
        tiledBox(pose, vc, plate, -1.46F, 4.14F, -1.46F, 1.46F, 4.86F, 1.46F, lights, 245, 245, 250);
        // Stepped brass upper cornice framing the recessed top deck
        tiledBox(pose, vc, trim, -1.50F, 4.84F,  1.24F,  1.50F, 5.00F,  1.50F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim, -1.50F, 4.84F, -1.50F,  1.50F, 5.00F, -1.24F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim,  1.24F, 4.84F, -1.24F,  1.50F, 5.00F,  1.24F, lights, 255, 255, 255);
        tiledBox(pose, vc, trim, -1.50F, 4.84F, -1.24F, -1.24F, 5.00F,  1.24F, lights, 255, 255, 255);
        // Recessed top deck & central hydraulic pressure dome
        tiledBox(pose, vc, deck,  -1.24F, 4.86F, -1.24F, 1.24F, 4.94F, 1.24F, lights, 240, 245, 250);
        tiledBox(pose, vc, plate, -0.58F, 4.94F, -0.58F, 0.58F, 5.03F, 0.58F, lights, 245, 245, 250);
        tiledBox(pose, vc, trim,  -0.62F, 4.92F, -0.62F, 0.62F, 4.98F, 0.62F, lights, 255, 255, 255);
        // 4 glowing emerald pressure vents along the crown sides
        tiledBox(pose, vc, glow, -0.90F, 4.40F,  1.45F,  0.90F, 4.58F,  1.48F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow, -0.90F, 4.40F, -1.48F,  0.90F, 4.58F, -1.45F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow,  1.45F, 4.40F, -0.90F,  1.48F, 4.58F,  0.90F, fullBright, gr, gg, gb);
        tiledBox(pose, vc, glow, -1.48F, 4.40F, -0.90F, -1.45F, 4.58F,  0.90F, fullBright, gr, gg, gb);

        poseStack.popPose();
    }

    private static void drawShaftAndClaw(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite chrome, TextureAtlasSprite casing,
                                         float anchorX, float anchorY, float anchorZ,
                                         float cx, float cy, float cz,
                                         float dirX, float dirZ, float drop, float inward, float clamp, int light) {
        int[] l = {light, light, light, light, light, light};
        tiledBox(pose, vc, casing, anchorX - 0.24F, anchorY + 0.36F, anchorZ - 0.24F,
                anchorX + 0.24F, anchorY + 0.499F, anchorZ + 0.24F, l, 220, 220, 225);
        if (drop > 0.01F) {
            tiledBox(pose, vc, casing, anchorX - 0.11F, cy + 0.42F, anchorZ - 0.11F,
                    anchorX + 0.11F, anchorY + 0.44F, anchorZ + 0.11F, l, 185, 190, 200);
            float sleeveBot = anchorY + 0.42F - drop * 0.5F;
            tiledBox(pose, vc, chrome, anchorX - 0.15F, sleeveBot, anchorZ - 0.15F,
                    anchorX + 0.15F, anchorY + 0.42F, anchorZ + 0.15F, l, 200, 205, 215);
        }
        if (inward > 0.01F) {
            float minX = Math.min(anchorX, cx) - (dirX == 0 ? 0.10F : 0.06F);
            float maxX = Math.max(anchorX, cx) + (dirX == 0 ? 0.10F : 0.06F);
            float minZ = Math.min(anchorZ, cz) - (dirZ == 0 ? 0.10F : 0.06F);
            float maxZ = Math.max(anchorZ, cz) + (dirZ == 0 ? 0.10F : 0.06F);
            tiledBox(pose, vc, chrome, minX, cy + 0.42F, minZ, maxX, cy + 0.58F, maxZ, l, 210, 215, 225);
        }
        drawClaw(pose, vc, chrome, casing, cx, cy, cz, dirX, dirZ, clamp, light);
    }

    private static void drawClaw(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite chrome, TextureAtlasSprite casing,
                                 float cx, float cy, float cz, float dirX, float dirZ, float clamp, int light) {
        int[] l = {light, light, light, light, light, light};
        tiledBox(pose, vc, casing, cx - 0.34F, cy + 0.46F, cz - 0.34F,
                cx + 0.34F, cy + 0.499F, cz + 0.34F, l, 215, 220, 230);
        float offsetX = (dirX != 0 ? 0.46F - 0.12F * clamp : 0.46F);
        float offsetZ = (dirZ != 0 ? 0.46F - 0.12F * clamp : 0.46F);
        float p = 0.055F;
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float px = cx + sx * offsetX;
                float pz = cz + sz * offsetZ;
                float armMinX = Math.min(cx + sx * 0.25F, px) - 0.04F;
                float armMaxX = Math.max(cx + sx * 0.25F, px) + 0.04F;
                float armMinZ = Math.min(cz + sz * 0.25F, pz) - 0.04F;
                float armMaxZ = Math.max(cz + sz * 0.25F, pz) + 0.04F;
                tiledBox(pose, vc, chrome, armMinX, cy + 0.47F, armMinZ, armMaxX, cy + 0.498F, armMaxZ, l, 230, 235, 245);
                tiledBox(pose, vc, chrome, px - p, cy - 0.32F, pz - p, px + p, cy + 0.495F, pz + p, l, 230, 235, 245);
                tiledBox(pose, vc, casing, px - p - (sx > 0 ? 0.07F : 0.0F), cy - 0.38F, pz - p - (sz > 0 ? 0.07F : 0.0F),
                        px + p + (sx < 0 ? 0.07F : 0.0F), cy - 0.30F, pz + p + (sz < 0 ? 0.07F : 0.0F), l, 180, 185, 195);
            }
        }
    }

    /**
     * Draws an axis-aligned box with strict 1:1 pixel-accurate tiled UVs (1.0 block = 16x16 texels).
     * Any face larger than 1 block is automatically subdivided into <=1-block tiles; small trims sample exact sub-UVs.
     */
    private static void tiledBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 int[] lights, int r, int g, int b) {
        // Top (+Y): width = X, height = Z
        tiledFace(pose, vc, s, x0, y1, z0, 1, 0, 0, x1 - x0, 0, 0, 1, z1 - z0,  0,  1,  0, lights[0], r, g, b);
        // Bottom (-Y): width = X, height = -Z
        tiledFace(pose, vc, s, x0, y0, z1, 1, 0, 0, x1 - x0, 0, 0, -1, z1 - z0, 0, -1,  0, lights[1], r, g, b);
        // South (+Z): width = X, height = -Y
        tiledFace(pose, vc, s, x0, y1, z1, 1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0,  0,  1, lights[2], r, g, b);
        // North (-Z): width = -X, height = -Y
        tiledFace(pose, vc, s, x1, y1, z0, -1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0, 0, -1, lights[3], r, g, b);
        // East (+X): width = -Z, height = -Y
        tiledFace(pose, vc, s, x1, y1, z1, 0, 0, -1, z1 - z0, 0, -1, 0, y1 - y0, 1, 0,  0, lights[4], r, g, b);
        // West (-X): width = +Z, height = -Y
        tiledFace(pose, vc, s, x0, y1, z0, 0, 0, 1, z1 - z0, 0, -1, 0, y1 - y0, -1, 0,  0, lights[5], r, g, b);
    }

    private static void tiledFace(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                  float ox, float oy, float oz,
                                  float ux, float uy, float uz, float width,
                                  float vx, float vy, float vz, float height,
                                  float nx, float ny, float nz, int light, int r, int g, int b) {
        if (width <= 1.0E-4F || height <= 1.0E-4F) return;
        float u0 = s.getU0(), uSpan = s.getU1() - u0;
        float v0 = s.getV0(), vSpan = s.getV1() - v0;
        for (float uPos = 0.0F; uPos < width - 1.0E-4F; uPos += 1.0F) {
            float dw = Math.min(1.0F, width - uPos);
            float ua = u0;
            float ub = u0 + uSpan * dw;
            for (float vPos = 0.0F; vPos < height - 1.0E-4F; vPos += 1.0F) {
                float dh = Math.min(1.0F, height - vPos);
                float va = v0;
                float vb = v0 + vSpan * dh;

                float ax = ox + ux * uPos + vx * vPos;
                float ay = oy + uy * uPos + vy * vPos;
                float az = oz + uz * uPos + vz * vPos;

                float bx = ax + vx * dh, by = ay + vy * dh, bz = az + vz * dh;
                float cx = bx + ux * dw, cy = by + uy * dw, cz = bz + uz * dw;
                float dx = ax + ux * dw, dy = ay + uy * dw, dz = az + uz * dw;

                vc.addVertex(pose, ax, ay, az).setColor(r, g, b, 255).setUv(ua, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, bx, by, bz).setColor(r, g, b, 255).setUv(ua, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, 255).setUv(ub, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, 255).setUv(ub, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
            }
        }
    }

    private static void quadSingle(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                   float ax, float ay, float az, float bx, float by, float bz,
                                   float cx, float cy, float cz, float dx, float dy, float dz,
                                   float nx, float ny, float nz, int light, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void drawUnitBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    int r, int g, int b, int a, int light) {
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, -1);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y0, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y0, z0).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x1, y1, z0).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 1, 0, 0);
        vc.addVertex(pose, x0, y1, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y0, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
        vc.addVertex(pose, x0, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -1, 0, 0);
    }
}
