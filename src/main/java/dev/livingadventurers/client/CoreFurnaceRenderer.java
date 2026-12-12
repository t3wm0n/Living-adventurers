package dev.livingadventurers.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.furnace.CoreFurnaceBlock;
import dev.livingadventurers.furnace.CoreFurnaceBlockEntity;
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
 * Draws the assembled 3x3x4 Core Furnace as a sculpted 3D forged-iron & bronze blast furnace:
 * stepped plinth, 4 corner buttresses with bronze clamping bands, recessed animated firebox with 3D iron grate,
 * cornice crown, per-face world lighting, and 3D overlays for installed Volcano, Heat Vent and Valve modules.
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

        // Per-face lighting sampled just outside each face of the 3x3x4 body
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
        // Transform into furnace-local space: origin = bottom-center of base, local +Z = front, local +X = left, local +Y = up
        poseStack.translate(0.5 + back.getStepX(), -1.0, 0.5 + back.getStepZ());
        poseStack.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));

        // 1. Main sculpted furnace body (inset 0.08 on sides and 0.12 on top so pillars/plinth/cornice sit in crisp 3D relief)
        float bx0 = -1.42F, bx1 = 1.42F;
        float bz0 = -1.42F, bz1 = 1.42F;
        float by0 = 0.002F, by1 = 3.88F;
        quad(pose, vc, topSprite,   bx0, by1, bz0, bx0, by1, bz1, bx1, by1, bz1, bx1, by1, bz0, 0, 1, 0, topLight);
        quad(pose, vc, botSprite,   bx0, by0, bz1, bx0, by0, bz0, bx1, by0, bz0, bx1, by0, bz1, 0, -1, 0, botLight);
        quad(pose, vc, frontSprite, bx0, by1, bz1, bx0, by0, bz1, bx1, by0, bz1, bx1, by1, bz1, 0, 0, 1, frontLight);
        quad(pose, vc, sideSprite,  bx1, by1, bz0, bx1, by0, bz0, bx0, by0, bz0, bx0, by1, bz0, 0, 0, -1, backLight);
        quad(pose, vc, sideSprite,  bx1, by1, bz1, bx1, by0, bz1, bx1, by0, bz0, bx1, by1, bz0, 1, 0, 0, leftLight);
        quad(pose, vc, sideSprite,  bx0, by1, bz0, bx0, by0, bz0, bx0, by0, bz1, bx0, by1, bz1, -1, 0, 0, rightLight);

        // 2. Heavy stepped base plinth (y = 0.0 .. 0.34) + bevel lip (0.34 .. 0.42)
        box(pose, vc, trimSprite,   -1.50F, 0.00F, -1.50F,  1.50F, 0.28F,  1.50F, lights, 225, 225, 230);
        box(pose, vc, casingSprite, -1.46F, 0.28F, -1.46F,  1.46F, 0.38F,  1.46F, lights, 235, 235, 240);

        // 3. Four heavy corner buttresses / pillars (y = 0.28 .. 4.00) + bronze clamping bands
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                float px0 = sx < 0 ? -1.50F : 1.20F;
                float px1 = sx < 0 ? -1.20F : 1.50F;
                float pz0 = sz < 0 ? -1.50F : 1.20F;
                float pz1 = sz < 0 ? -1.20F : 1.50F;
                box(pose, vc, casingSprite, px0, 0.28F, pz0, px1, 4.00F, pz1, lights, 240, 240, 245);

                // Three bronze clamping collars wrapping each corner pillar
                float bxMin = sx < 0 ? -1.515F : 1.185F;
                float bxMax = sx < 0 ? -1.185F : 1.515F;
                float bzMin = sz < 0 ? -1.515F : 1.185F;
                float bzMax = sz < 0 ? -1.185F : 1.515F;
                box(pose, vc, trimSprite, bxMin, 0.90F, bzMin, bxMax, 1.08F, bzMax, lights, 255, 255, 255);
                box(pose, vc, trimSprite, bxMin, 2.02F, bzMin, bxMax, 2.20F, bzMax, lights, 255, 255, 255);
                box(pose, vc, trimSprite, bxMin, 3.06F, bzMin, bxMax, 3.24F, bzMax, lights, 255, 255, 255);
            }
        }

        // 4. Stepped top cornice frame (y = 3.80 .. 4.00) framing the recessed roof deck
        box(pose, vc, trimSprite, -1.20F, 3.80F,  1.26F,  1.20F, 4.00F,  1.50F, lights, 245, 245, 250);
        box(pose, vc, trimSprite, -1.20F, 3.80F, -1.50F,  1.20F, 4.00F, -1.26F, lights, 245, 245, 250);
        box(pose, vc, trimSprite,  1.26F, 3.80F, -1.20F,  1.50F, 4.00F,  1.20F, lights, 245, 245, 250);
        box(pose, vc, trimSprite, -1.50F, 3.80F, -1.20F, -1.26F, 4.00F,  1.20F, lights, 245, 245, 250);

        // 5. 3D Front Furnace Maw arch frame, sill ledge, lintel & vertical iron grate bars (on +Z face)
        // Left & right forged hearth jambs
        box(pose, vc, casingSprite, -0.72F, 0.96F, 1.42F, -0.56F, 2.54F, 1.50F, lights, 235, 235, 240);
        box(pose, vc, casingSprite,  0.56F, 0.96F, 1.42F,  0.72F, 2.54F, 1.50F, lights, 235, 235, 240);
        // Heavy stepped bronze hearth sill ledge
        box(pose, vc, trimSprite, -0.78F, 0.84F, 1.42F, 0.78F, 0.98F, 1.53F, lights, 255, 255, 255);
        // Heavy forged arch lintel & stepped keystone
        box(pose, vc, trimSprite, -0.76F, 2.54F, 1.42F, 0.76F, 2.72F, 1.52F, lights, 255, 255, 255);
        box(pose, vc, trimSprite, -0.22F, 2.66F, 1.44F, 0.22F, 2.86F, 1.54F, lights, 255, 255, 255);
        // 3 vertical forged-iron grate bars standing in front of the glowing animated firebox
        int barR = lit ? 195 : 140;
        int barG = lit ? 155 : 138;
        int barB = lit ? 140 : 150;
        for (float gx : new float[]{-0.27F, 0.0F, 0.27F}) {
            box(pose, vc, casingSprite, gx - 0.04F, 0.98F, 1.43F, gx + 0.04F, 2.54F, 1.48F, lights, barR, barG, barB);
        }

        // 6. Volcanic Block module — 4 pulsing glowing magma conduit ribs along the inner corner channels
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
                // Front & back magma channels
                box(pose, vc, volcanoSprite, rx0, 0.44F,  1.38F, rx1, 3.74F,  1.46F, glowLights, vr, vg, vb);
                box(pose, vc, volcanoSprite, rx0, 0.44F, -1.46F, rx1, 3.74F, -1.38F, glowLights, vr, vg, vb);
            }
            for (int sz : new int[]{-1, 1}) {
                float rz0 = sz < 0 ? -1.20F : 1.08F;
                float rz1 = sz < 0 ? -1.08F : 1.20F;
                // Left & right magma channels
                box(pose, vc, volcanoSprite,  1.38F, 0.44F, rz0,  1.46F, 3.74F, rz1, glowLights, vr, vg, vb);
                box(pose, vc, volcanoSprite, -1.46F, 0.44F, rz0, -1.38F, 3.74F, rz1, glowLights, vr, vg, vb);
            }
        }

        // 7. Heat Vent module — sculpted frost-steel chimney crown mounted on top center
        if (hasVent) {
            TextureAtlasSprite ventSide = atlas.apply(VENT_SIDE);
            TextureAtlasSprite ventTop = atlas.apply(VENT_TOP);
            int ventTopLight = lit ? LightTexture.FULL_BRIGHT : topLight;
            int[] ventLights = {topLight, topLight, topLight, topLight, topLight, topLight};
            // Raised chimney collar walls (hollow center with glowing exhaust grate)
            box(pose, vc, ventSide, -0.56F, 3.88F,  0.40F,  0.56F, 4.18F,  0.56F, ventLights, 255, 255, 255);
            box(pose, vc, ventSide, -0.56F, 3.88F, -0.56F,  0.56F, 4.18F, -0.40F, ventLights, 255, 255, 255);
            box(pose, vc, ventSide,  0.40F, 3.88F, -0.40F,  0.56F, 4.18F,  0.40F, ventLights, 255, 255, 255);
            box(pose, vc, ventSide, -0.56F, 3.88F, -0.40F, -0.40F, 4.18F,  0.40F, ventLights, 255, 255, 255);
            // Recessed exhaust grate inside the chimney throat
            quad(pose, vc, ventTop, -0.40F, 4.10F, -0.40F, -0.40F, 4.10F, 0.40F, 0.40F, 4.10F, 0.40F, 0.40F, 4.10F, -0.40F,
                    0, 1, 0, ventTopLight);
        }

        // 8. Input & Output Valve 3D port flanges rendered directly where the player placed them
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
                    if (lz == 1)  box(pose, vc, valveSprite, cx0, cy0,  1.42F, cx1, cy1,  1.505F, lights, 255, 255, 255);
                    if (lz == -1) box(pose, vc, valveSprite, cx0, cy0, -1.505F, cx1, cy1, -1.42F, lights, 255, 255, 255);
                    if (lx == 1)  box(pose, vc, valveSprite,  1.42F, cy0, cz0,  1.505F, cy1, cz1, lights, 255, 255, 255);
                    if (lx == -1) box(pose, vc, valveSprite, -1.505F, cy0, cz0, -1.42F, cy1, cz1, lights, 255, 255, 255);
                    if (dy == 3 && !(lx == 0 && lz == 0)) {
                        box(pose, vc, valveSprite, cx0, 3.88F, cz0, cx1, 3.96F, cz1, lights, 255, 255, 255);
                    }
                }
            }
        }

        poseStack.popPose();
    }

    /** Axis-aligned box in local furnace space. lights order: {top, bottom, +Z, -Z, +X, -X}. */
    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            int[] lights, int r, int g, int b) {
        quad(pose, vc, s, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0,  0,  1,  0, lights[0], r, g, b);
        quad(pose, vc, s, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1,  0, -1,  0, lights[1], r, g, b);
        quad(pose, vc, s, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1,  0,  0,  1, lights[2], r, g, b);
        quad(pose, vc, s, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0,  0,  0, -1, lights[3], r, g, b);
        quad(pose, vc, s, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0,  1,  0,  0, lights[4], r, g, b);
        quad(pose, vc, s, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1,  0,  0, lights[5], r, g, b);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int light) {
        quad(pose, vc, s, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, nx, ny, nz, light, 255, 255, 255);
    }

    /** Corners in CCW order: top-left, bottom-left, bottom-right, top-right. */
    private static void quad(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, int light, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        vertex(pose, vc, ax, ay, az, u0, v0, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, bx, by, bz, u0, v1, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, cx, cy, cz, u1, v1, nx, ny, nz, light, r, g, b);
        vertex(pose, vc, dx, dy, dz, u1, v0, nx, ny, nz, light, r, g, b);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, int r, int g, int b) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
