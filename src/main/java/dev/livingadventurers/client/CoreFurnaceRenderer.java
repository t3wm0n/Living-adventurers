package dev.livingadventurers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.furnace.CoreFurnaceBlock;
import dev.livingadventurers.furnace.CoreFurnaceBlockEntity;
import dev.livingadventurers.industry.IndustryRegistry;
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
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Draws the assembled 3x3x4 Core Furnace as a sculpted 3D forged-iron & bronze blast furnace.
 * Uses strict 1:1 pixel-accurate tiled UVs (1.0 block = 16x16 texels) on every pillar, plinth, cornice,
 * grate bar, magma channel, chimney, and valve rim so no element ever stretches or blurs.
 */
public class CoreFurnaceRenderer implements BlockEntityRenderer<CoreFurnaceBlockEntity> {
    private static final ResourceLocation FRONT = LivingAdventurers.id("block/furnace_mono_front");
    private static final ResourceLocation FRONT_LIT = LivingAdventurers.id("block/furnace_mono_front_lit");
    private static final ResourceLocation SIDE = LivingAdventurers.id("block/furnace_mono_side");
    private static final ResourceLocation SIDE_LIT = LivingAdventurers.id("block/furnace_mono_side_lit");
    private static final ResourceLocation TOP = LivingAdventurers.id("block/furnace_mono_top");
    private static final ResourceLocation BOTTOM = LivingAdventurers.id("block/furnace_mono_bottom");
    private static final ResourceLocation TRIM = LivingAdventurers.id("block/furnace_mono_trim");
    private static final ResourceLocation CASING = LivingAdventurers.id("block/core_furnace_casing");
    private static final ResourceLocation VOLCANO = LivingAdventurers.id("block/furnace_volcano");
    private static final ResourceLocation VENT_SIDE = LivingAdventurers.id("block/furnace_heat_vent_side");
    private static final ResourceLocation VENT_TOP = LivingAdventurers.id("block/furnace_heat_vent_top");
    private static final ResourceLocation INPUT_VALVE = LivingAdventurers.id("block/furnace_input_valve");
    private static final ResourceLocation OUTPUT_VALVE = LivingAdventurers.id("block/furnace_output_valve");
    private static final ResourceLocation CRUCIBLE = LivingAdventurers.id("block/furnace_crucible");

    public CoreFurnaceRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(CoreFurnaceBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(3.5, 4.5, 3.5);
    }

    private static int faceLight(Level level, BlockPos sample, boolean boost, int minBlockLight) {
        int packed = LevelRenderer.getLightColor(level, sample);
        if (!boost) return packed;
        return LightTexture.pack(Math.max(LightTexture.block(packed), minBlockLight), LightTexture.sky(packed));
    }

    @Override
    public void render(CoreFurnaceBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        BlockPos pos = be.getBlockPos();
        BlockState state = level == null ? be.getBlockState() : level.getBlockState(pos);
        if (level == null || !state.hasProperty(CoreFurnaceBlock.FORMED) || !state.getValue(CoreFurnaceBlock.FORMED)) return;

        Direction front = state.getValue(CoreFurnaceBlock.FACING);
        Direction back = front.getOpposite();
        Direction leftDir = front.getCounterClockWise();
        Direction rightDir = front.getClockWise();
        boolean lit = state.getValue(CoreFurnaceBlock.LIT);
        float heat = be.heatFraction();
        float time = level.getGameTime() + partialTick;

        BlockPos base = pos.relative(back).below();
        boolean hasVolcano = level.getBlockState(base.above(2)).is(ModRegistry.FURNACE_VOLCANO.get());
        boolean hasVent = level.getBlockState(base.above(3)).is(ModRegistry.FURNACE_HEAT_VENT.get());
        boolean hasCrucible = level.getBlockState(base.above(1)).is(IndustryRegistry.FURNACE_CRUCIBLE.get());

        int frontLight = faceLight(level, base.above(1).relative(front, 2), lit, 14);
        int backLight = faceLight(level, base.above(1).relative(back, 2), lit, 9);
        int leftLight = faceLight(level, base.above(1).relative(leftDir, 2), lit, 9);
        int rightLight = faceLight(level, base.above(1).relative(rightDir, 2), lit, 9);
        int topLight = faceLight(level, base.above(4), lit && hasVent, 12);
        int botLight = faceLight(level, base.below(), false, 0);
        int[] lights = {topLight, botLight, frontLight, backLight, leftLight, rightLight};

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite frontSprite = atlas.apply(lit ? FRONT_LIT : FRONT);
        TextureAtlasSprite sideSprite = atlas.apply(lit ? SIDE_LIT : SIDE);
        TextureAtlasSprite topSprite = atlas.apply(TOP);
        TextureAtlasSprite botSprite = atlas.apply(BOTTOM);
        TextureAtlasSprite trimSprite = atlas.apply(TRIM);
        TextureAtlasSprite casingSprite = atlas.apply(CASING);

        poseStack.pushPose();
        poseStack.translate(0.5 + back.getStepX(), -1.0, 0.5 + back.getStepZ());
        poseStack.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 1. Main 3x3x4 monolith body (48x64 & 48x48 textures mapped with exact pixel-matched inset UVs)
        float bx0 = -1.42F, bx1 = 1.42F;
        float bz0 = -1.42F, bz1 = 1.42F;
        float by0 = 0.002F, by1 = 3.88F;
        float uIn = 0.08F / 3.0F;
        float vTopIn = 0.12F / 4.0F;
        quadUv(pose, vc, topSprite,   bx0, by1, bz0, bx0, by1, bz1, bx1, by1, bz1, bx1, by1, bz0, uIn, 1.0F - uIn, uIn, 1.0F - uIn, 0, 1, 0, topLight, 255, 255, 255);
        quadUv(pose, vc, botSprite,   bx0, by0, bz1, bx0, by0, bz0, bx1, by0, bz0, bx1, by0, bz1, uIn, 1.0F - uIn, uIn, 1.0F - uIn, 0, -1, 0, botLight, 255, 255, 255);
        quadUv(pose, vc, frontSprite, bx0, by1, bz1, bx0, by0, bz1, bx1, by0, bz1, bx1, by1, bz1, uIn, 1.0F - uIn, vTopIn, 1.0F, 0, 0, 1, frontLight, 255, 255, 255);
        quadUv(pose, vc, sideSprite,  bx1, by1, bz0, bx1, by0, bz0, bx0, by0, bz0, bx0, by1, bz0, uIn, 1.0F - uIn, vTopIn, 1.0F, 0, 0, -1, backLight, 255, 255, 255);
        quadUv(pose, vc, sideSprite,  bx1, by1, bz1, bx1, by0, bz1, bx1, by0, bz0, bx1, by1, bz0, uIn, 1.0F - uIn, vTopIn, 1.0F, 1, 0, 0, leftLight, 255, 255, 255);
        quadUv(pose, vc, sideSprite,  bx0, by1, bz0, bx0, by0, bz0, bx0, by0, bz1, bx0, by1, bz1, uIn, 1.0F - uIn, vTopIn, 1.0F, -1, 0, 0, rightLight, 255, 255, 255);

        // 2. Heavy stepped base plinth (tiled 1:1 — crisp 16 px/block)
        tiledBox(pose, vc, trimSprite,   -1.50F, 0.00F, -1.50F,  1.50F, 0.28F,  1.50F, lights, 225, 225, 230);
        tiledBox(pose, vc, casingSprite, -1.46F, 0.28F, -1.46F,  1.46F, 0.38F,  1.46F, lights, 235, 235, 240);

        // 3. Four heavy corner buttresses + 3 bronze clamping collars (tiled 1:1)
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float px0 = sx < 0 ? -1.50F : 1.20F;
                float px1 = sx < 0 ? -1.20F : 1.50F;
                float pz0 = sz < 0 ? -1.50F : 1.20F;
                float pz1 = sz < 0 ? -1.20F : 1.50F;
                tiledBox(pose, vc, casingSprite, px0, 0.28F, pz0, px1, 4.00F, pz1, lights, 240, 240, 245);

                float bxMin = sx < 0 ? -1.515F : 1.185F;
                float bxMax = sx < 0 ? -1.185F : 1.515F;
                float bzMin = sz < 0 ? -1.515F : 1.185F;
                float bzMax = sz < 0 ? -1.185F : 1.515F;
                tiledBox(pose, vc, trimSprite, bxMin, 0.90F, bzMin, bxMax, 1.08F, bzMax, lights, 255, 255, 255);
                tiledBox(pose, vc, trimSprite, bxMin, 2.02F, bzMin, bxMax, 2.20F, bzMax, lights, 255, 255, 255);
                tiledBox(pose, vc, trimSprite, bxMin, 3.06F, bzMin, bxMax, 3.24F, bzMax, lights, 255, 255, 255);
            }
        }

        // 4. Stepped top cornice frame (tiled 1:1)
        tiledBox(pose, vc, trimSprite, -1.20F, 3.80F,  1.26F,  1.20F, 4.00F,  1.50F, lights, 245, 245, 250);
        tiledBox(pose, vc, trimSprite, -1.20F, 3.80F, -1.50F,  1.20F, 4.00F, -1.26F, lights, 245, 245, 250);
        tiledBox(pose, vc, trimSprite,  1.26F, 3.80F, -1.20F,  1.50F, 4.00F,  1.20F, lights, 245, 245, 250);
        tiledBox(pose, vc, trimSprite, -1.50F, 3.80F, -1.20F, -1.26F, 4.00F,  1.20F, lights, 245, 245, 250);

        // 5. 3D Front Furnace Maw arch frame, sill ledge, lintel & vertical grate bars (tiled 1:1)
        tiledBox(pose, vc, casingSprite, -0.72F, 0.96F, 1.42F, -0.56F, 2.54F, 1.50F, lights, 235, 235, 240);
        tiledBox(pose, vc, casingSprite,  0.56F, 0.96F, 1.42F,  0.72F, 2.54F, 1.50F, lights, 235, 235, 240);
        tiledBox(pose, vc, trimSprite,   -0.78F, 0.84F, 1.42F,  0.78F, 0.98F, 1.53F, lights, 255, 255, 255);
        tiledBox(pose, vc, trimSprite,   -0.76F, 2.54F, 1.42F,  0.76F, 2.72F, 1.52F, lights, 255, 255, 255);
        tiledBox(pose, vc, trimSprite,   -0.22F, 2.66F, 1.44F,  0.22F, 2.86F, 1.54F, lights, 255, 255, 255);
        int barR = lit ? 195 : 140;
        int barG = lit ? 155 : 138;
        int barB = lit ? 140 : 150;
        for (float gx : new float[]{-0.27F, 0.0F, 0.27F}) {
            tiledBox(pose, vc, casingSprite, gx - 0.04F, 0.98F, 1.43F, gx + 0.04F, 2.54F, 1.48F, lights, barR, barG, barB);
        }

        // 5b. Furnace Crucible module — bronze alloy trough lip & conduits (tiled 1:1)
        if (hasCrucible) {
            TextureAtlasSprite crucibleSprite = atlas.apply(CRUCIBLE);
            int[] glowLights = {LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
                    LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT};
            tiledBox(pose, vc, crucibleSprite, -0.54F, 0.98F, 1.44F,  0.54F, 1.24F, 1.56F, lit ? glowLights : lights, 255, 225, 190);
            tiledBox(pose, vc, trimSprite,     -0.90F, 1.10F, 1.40F, -0.72F, 2.38F, 1.51F, lights, 235, 195, 145);
            tiledBox(pose, vc, trimSprite,      0.72F, 1.10F, 1.40F,  0.90F, 2.38F, 1.51F, lights, 235, 195, 145);
        }

        // 6. Volcanic Block module — 4 pulsing glowing magma conduit ribs (tiled 1:1 vertically!)
        if (hasVolcano) {
            TextureAtlasSprite volcanoSprite = atlas.apply(VOLCANO);
            float pulse = lit ? (0.85F + 0.15F * Mth.sin(time * 0.18F)) : (0.55F + 0.20F * heat);
            int vr = Math.round(255 * Math.min(1.0F, pulse + 0.15F));
            int vg = Math.round(235 * pulse);
            int vb = Math.round(210 * pulse);
            int[] glowLights = {LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT,
                    LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT, LightTexture.FULL_BRIGHT};
            for (int sx : new int[]{-1, 1}) {
                float rx0 = sx < 0 ? -1.20F : 1.08F;
                float rx1 = sx < 0 ? -1.08F : 1.20F;
                tiledBox(pose, vc, volcanoSprite, rx0, 0.44F,  1.38F, rx1, 3.74F,  1.46F, glowLights, vr, vg, vb);
                tiledBox(pose, vc, volcanoSprite, rx0, 0.44F, -1.46F, rx1, 3.74F, -1.38F, glowLights, vr, vg, vb);
            }
            for (int sz : new int[]{-1, 1}) {
                float rz0 = sz < 0 ? -1.20F : 1.08F;
                float rz1 = sz < 0 ? -1.08F : 1.20F;
                tiledBox(pose, vc, volcanoSprite,  1.38F, 0.44F, rz0,  1.46F, 3.74F, rz1, glowLights, vr, vg, vb);
                tiledBox(pose, vc, volcanoSprite, -1.46F, 0.44F, rz0, -1.38F, 3.74F, rz1, glowLights, vr, vg, vb);
            }
        }

        // 7. Heat Vent module — sculpted chimney crown (tiled 1:1)
        if (hasVent) {
            TextureAtlasSprite ventSide = atlas.apply(VENT_SIDE);
            TextureAtlasSprite ventTop = atlas.apply(VENT_TOP);
            int ventTopLight = lit ? LightTexture.FULL_BRIGHT : topLight;
            int[] ventLights = {topLight, topLight, topLight, topLight, topLight, topLight};
            tiledBox(pose, vc, ventSide, -0.56F, 3.88F,  0.40F,  0.56F, 4.18F,  0.56F, ventLights, 255, 255, 255);
            tiledBox(pose, vc, ventSide, -0.56F, 3.88F, -0.56F,  0.56F, 4.18F, -0.40F, ventLights, 255, 255, 255);
            tiledBox(pose, vc, ventSide,  0.40F, 3.88F, -0.40F,  0.56F, 4.18F,  0.40F, ventLights, 255, 255, 255);
            tiledBox(pose, vc, ventSide, -0.56F, 3.88F, -0.40F, -0.40F, 4.18F,  0.40F, ventLights, 255, 255, 255);
            quadUv(pose, vc, ventTop, -0.40F, 4.10F, -0.40F, -0.40F, 4.10F, 0.40F, 0.40F, 4.10F, 0.40F, 0.40F, 4.10F, -0.40F,
                    0.1F, 0.9F, 0.1F, 0.9F, 0, 1, 0, ventTopLight, 255, 255, 255);
        }

        // 8. Input & Output Valve 3D port flanges (crisp square emblem on outer face + 1:1 tiled side rims)
        TextureAtlasSprite inSprite = atlas.apply(INPUT_VALVE);
        TextureAtlasSprite outSprite = atlas.apply(OUTPUT_VALVE);
        for (int dy = 0; dy <= 3; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    if (p.equals(pos)) continue;
                    BlockState bs = level.getBlockState(p);
                    boolean isIn = bs.is(ModRegistry.FURNACE_INPUT_VALVE.get());
                    boolean isOut = !isIn && bs.is(ModRegistry.FURNACE_OUTPUT_VALVE.get());
                    if (!isIn && !isOut) continue;
                    TextureAtlasSprite valveSprite = isIn ? inSprite : outSprite;
                    int lx = dx * leftDir.getStepX() + dz * leftDir.getStepZ();
                    int lz = dx * front.getStepX() + dz * front.getStepZ();
                    float cy0 = dy + 0.16F, cy1 = dy + 0.84F;
                    float cx0 = lx - 0.34F, cx1 = lx + 0.34F;
                    float cz0 = lz - 0.34F, cz1 = lz + 0.34F;
                    if (lz == 1)  drawValveFlange(pose, vc, casingSprite, valveSprite, cx0, cy0,  1.42F, cx1, cy1,  1.505F, 2, lights);
                    if (lz == -1) drawValveFlange(pose, vc, casingSprite, valveSprite, cx0, cy0, -1.505F, cx1, cy1, -1.42F, 3, lights);
                    if (lx == 1)  drawValveFlange(pose, vc, casingSprite, valveSprite,  1.42F, cy0, cz0,  1.505F, cy1, cz1, 4, lights);
                    if (lx == -1) drawValveFlange(pose, vc, casingSprite, valveSprite, -1.505F, cy0, cz0, -1.42F, cy1, cz1, 5, lights);
                    if (dy == 3 && !(lx == 0 && lz == 0)) {
                        drawValveFlange(pose, vc, casingSprite, valveSprite, cx0, 3.88F, cz0, cx1, 3.96F, cz1, 0, lights);
                    }
                }
            }
        }

        poseStack.popPose();
    }

    /** Draws a valve collar with 1:1 tiled casing sides and a full crisp port emblem on its outward face. */
    private static void drawValveFlange(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite rim, TextureAtlasSprite emblem,
                                        float x0, float y0, float z0, float x1, float y1, float z1, int faceIdx, int[] lights) {
        tiledBox(pose, vc, rim, x0, y0, z0, x1, y1, z1, lights, 240, 240, 245);
        float e = 0.002F;
        switch (faceIdx) {
            case 0 -> quadUv(pose, vc, emblem, x0, y1 + e, z0, x0, y1 + e, z1, x1, y1 + e, z1, x1, y1 + e, z0, 0, 1, 0, 1, 0, 1, 0, lights[0], 255, 255, 255);
            case 2 -> quadUv(pose, vc, emblem, x0, y1, z1 + e, x0, y0, z1 + e, x1, y0, z1 + e, x1, y1, z1 + e, 0, 1, 0, 1, 0, 0, 1, lights[2], 255, 255, 255);
            case 3 -> quadUv(pose, vc, emblem, x1, y1, z0 - e, x1, y0, z0 - e, x0, y0, z0 - e, x0, y1, z0 - e, 0, 1, 0, 1, 0, 0, -1, lights[3], 255, 255, 255);
            case 4 -> quadUv(pose, vc, emblem, x1 + e, y1, z1, x1 + e, y0, z1, x1 + e, y0, z0, x1 + e, y1, z0, 0, 1, 0, 1, 1, 0, 0, lights[4], 255, 255, 255);
            case 5 -> quadUv(pose, vc, emblem, x0 - e, y1, z0, x0 - e, y0, z0, x0 - e, y0, z1, x0 - e, y1, z1, 0, 1, 0, 1, -1, 0, 0, lights[5], 255, 255, 255);
            default -> {}
        }
    }

    /** Pixel-accurate tiled axis-aligned box: 1.0 block = 16x16 texels with zero stretching. */
    private static void tiledBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 int[] lights, int r, int g, int b) {
        tiledFace(pose, vc, s, x0, y1, z0, 1, 0, 0, x1 - x0, 0, 0, 1, z1 - z0,  0,  1,  0, lights[0], r, g, b);
        tiledFace(pose, vc, s, x0, y0, z1, 1, 0, 0, x1 - x0, 0, 0, -1, z1 - z0, 0, -1,  0, lights[1], r, g, b);
        tiledFace(pose, vc, s, x0, y1, z1, 1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0,  0,  1, lights[2], r, g, b);
        tiledFace(pose, vc, s, x1, y1, z0, -1, 0, 0, x1 - x0, 0, -1, 0, y1 - y0, 0, 0, -1, lights[3], r, g, b);
        tiledFace(pose, vc, s, x1, y1, z1, 0, 0, -1, z1 - z0, 0, -1, 0, y1 - y0, 1, 0,  0, lights[4], r, g, b);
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
            // Center small widths (< 0.5 block) on the middle of the sprite so thin ribs grab the bright center
            float uOff = width < 0.5F ? (1.0F - dw) * 0.5F : 0.0F;
            float ua = u0 + uSpan * uOff;
            float ub = u0 + uSpan * (uOff + dw);
            for (float vPos = 0.0F; vPos < height - 1.0E-4F; vPos += 1.0F) {
                float dh = Math.min(1.0F, height - vPos);
                float vOff = height < 0.5F ? (1.0F - dh) * 0.5F : 0.0F;
                float va = v0 + vSpan * vOff;
                float vb = v0 + vSpan * (vOff + dh);

                float ax = ox + ux * uPos + vx * vPos;
                float ay = oy + uy * uPos + vy * vPos;
                float az = oz + uz * uPos + vz * vPos;
                float bx = ax + vx * dh, by = ay + vy * dh, bz = az + vz * dh;
                float cx = bx + ux * dw, cy = by + uy * dw, cz = bz + uz * dw;
                float dx = ax + ux * dw, dy = ay + uy * dw, dz = az + uz * dw;

                vertex(pose, vc, ax, ay, az, ua, va, nx, ny, nz, light, r, g, b);
                vertex(pose, vc, bx, by, bz, ua, vb, nx, ny, nz, light, r, g, b);
                vertex(pose, vc, cx, cy, cz, ub, vb, nx, ny, nz, light, r, g, b);
                vertex(pose, vc, dx, dy, dz, ub, va, nx, ny, nz, light, r, g, b);
            }
        }
    }

    private static void quadUv(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                               float ax, float ay, float az, float bx, float by, float bz,
                               float cx, float cy, float cz, float dx, float dy, float dz,
                               float uf0, float uf1, float vf0, float vf1,
                               float nx, float ny, float nz, int light, int r, int g, int b) {
        float u0 = s.getU0(), uSpan = s.getU1() - u0;
        float v0 = s.getV0(), vSpan = s.getV1() - v0;
        float ua = u0 + uSpan * uf0, ub = u0 + uSpan * uf1;
        float va = v0 + vSpan * vf0, vb = v0 + vSpan * vf1;
        vertex(pose, vc, ax, ay, az, ua, va, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, bx, by, bz, ua, vb, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, cx, cy, cz, ub, vb, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, dx, dy, dz, ub, va, nx, ny, nz, light, r, g, b);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, int r, int g, int b) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
