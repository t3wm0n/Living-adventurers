package dev.livingadventurers.industry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlock;
import dev.livingadventurers.industry.excavator.RotaryExcavatorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import javax.annotation.Nullable;

/**
 * Unified Renderer for the Grounded 5x3x3 Control-Room Docking Station ("Пультовая + Контейнер для руд")
 * AND the Descending GeckoLib 4 Bucket-Wheel Excavator inside the Ø23 Circular Quarry!
 */
public class RotaryExcavatorRenderer extends GeoBlockRenderer<RotaryExcavatorBlockEntity> {
    private static final ResourceLocation LASER      = LivingAdventurers.id("block/assembler_laser");
    private static final ResourceLocation TRIM       = LivingAdventurers.id("block/assembler_trim");
    private static final ResourceLocation GLASS      = LivingAdventurers.id("block/tungsten_glass");
    private static final ResourceLocation DOCK_HULL  = LivingAdventurers.id("block/dock_hull");
    private static final ResourceLocation DOCK_HAZ   = LivingAdventurers.id("block/dock_hazard");
    private static final ResourceLocation DOCK_VENTS = LivingAdventurers.id("block/dock_vents");
    private static final ResourceLocation DOCK_SCRN  = LivingAdventurers.id("block/dock_screen");
    private static final ResourceLocation DOCK_ORE   = LivingAdventurers.id("block/dock_ore_pile");

    public RotaryExcavatorRenderer(BlockEntityRendererProvider.Context context) {
        super(new RotaryExcavatorModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public RenderType getRenderType(RotaryExcavatorBlockEntity animatable, ResourceLocation texture,
                                    @Nullable MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override public int getViewDistance() { return 224; }
    @Override public boolean shouldRenderOffScreen(RotaryExcavatorBlockEntity be) { return true; }

    @Override
    public AABB getRenderBoundingBox(RotaryExcavatorBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(28.0, 112.0, 28.0);
    }

    @Override
    public void render(RotaryExcavatorBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Level level = be.getLevel();
        if (level == null) return;
        BlockState state = level.getBlockState(be.getBlockPos());
        if (!state.hasProperty(RotaryExcavatorBlock.FORMED) || !state.getValue(RotaryExcavatorBlock.FORMED)) return;

        ClientLoopSounds.ensureExcavatorLoop(be);

        Direction front = be.facing();
        Direction back = front.getOpposite();
        float descent = be.smoothDescent(partialTick);
        int dockLight = LevelRenderer.getLightColor(level, be.getBlockPos().above(2));

        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite laser = atlas.apply(LASER);
        TextureAtlasSprite trim = atlas.apply(TRIM);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        // 1. Render Unified 5x3x3 Control-Room Docking Station + Top Ore Container ("Пультовая + Контейнер для руд")
        renderDockingStation(be, poseStack, vc, atlas, front, back, dockLight);

        // 2. Render up to 2 Mini-Addons snapped onto the Docking Station's rear-center panel (2, 1, 2)
        BlockPos addonPos = be.addonPanelBlockPos();
        poseStack.pushPose();
        poseStack.translate(addonPos.getX() - be.getBlockPos().getX(),
                addonPos.getY() - be.getBlockPos().getY(),
                addonPos.getZ() - be.getBlockPos().getZ());
        MiniAddonRenderer.render(be.addonMountFace(), be, poseStack, buffer);
        poseStack.popPose();

        // Pit center relative to Controller (0, 0, 0): 13 blocks forward along `front`
        float cx = 0.5F + front.getStepX() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD;
        float cz = 0.5F + front.getStepZ() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD;

        // 3. Render thin connecting ore/power pipe entering directly into the Top Ore Container!
        renderUmbilicalPipe(poseStack.last(), vc, trim, laser, front, back, cx, cz, descent, dockLight, be.clientWorking());

        // 4. Render Circular Quarry Boundary Markers (R = 11 -> Ø23)
        if (be.clientShowMarkers()) {
            renderCircularMarkers(be, poseStack.last(), vc, laser, cx, cz);
        }

        // 5. Render the Detailed GeckoLib Bucket-Wheel Excavator inside the circular pit (silky smooth!)
        poseStack.pushPose();
        poseStack.translate(front.getStepX() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD,
                -1.0 - descent,
                front.getStepZ() * RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD);
        super.render(be, partialTick, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    /**
     * Renders the unified 5x3x3 Control Room ("Пультовая", y=0..2) and Top Ore Bunker ("Контейнер для руд", y=2..3).
     * Local coordinates: X in [-2.5..+2.5] (front.CCW), Y in [0..3], Z in [-1.5 (rear) .. +1.5 (front toward pit)].
     */
    private void renderDockingStation(RotaryExcavatorBlockEntity be, PoseStack poseStack, VertexConsumer vc,
                                      java.util.function.Function<ResourceLocation, TextureAtlasSprite> atlas,
                                      Direction front, Direction back, int light) {
        TextureAtlasSprite hull  = atlas.apply(DOCK_HULL);
        TextureAtlasSprite haz   = atlas.apply(DOCK_HAZ);
        TextureAtlasSprite vents = atlas.apply(DOCK_VENTS);
        TextureAtlasSprite scrn  = atlas.apply(DOCK_SCRN);
        TextureAtlasSprite ore   = atlas.apply(DOCK_ORE);
        TextureAtlasSprite trim  = atlas.apply(TRIM);
        TextureAtlasSprite glass = atlas.apply(GLASS);
        TextureAtlasSprite laser = atlas.apply(LASER);

        boolean working = be.clientWorking();
        int fillPct = be.clientFillPct();
        int stR = working ? 72 : 255, stG = working ? 242 : 190, stB = working ? 186 : 64;

        poseStack.pushPose();
        poseStack.translate(0.5 + back.getStepX() * 1.0, -1.0, 0.5 + back.getStepZ() * 1.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-front.toYRot()));
        PoseStack.Pose p = poseStack.last();

        // A. Heavy Armored Foundation Plinth (5x3, y = 0.00..0.34)
        box(p, vc, trim, -2.495F, 0.002F, -1.495F,  2.495F, 0.22F,  1.495F, light, 210, 218, 228);
        box(p, vc, haz,  -2.46F,  0.22F,  -1.46F,   2.46F,  0.34F,  1.46F,  light, 245, 245, 245);

        // B. Left & Right Side Equipment / Transformer Wings (x = -2.48..-1.50 and +1.50..+2.48, y = 0.34..1.92)
        for (float sx : new float[]{-2.48F, 1.50F}) {
            box(p, vc, hull,  sx,         0.34F, -1.46F, sx + 0.98F, 1.82F,  1.42F, light, 235, 240, 248);
            box(p, vc, trim,  sx - 0.01F, 1.82F, -1.48F, sx + 0.99F, 1.96F,  1.46F, light, 200, 210, 222);
            // Side cooling vents on outer face
            float vx0 = sx < 0 ? sx - 0.015F : sx + 0.96F;
            float vx1 = sx < 0 ? sx + 0.03F  : sx + 0.995F;
            box(p, vc, vents, vx0, 0.58F, -0.95F, vx1, 1.58F, 0.95F, light, 240, 245, 250);
            // Front yellow-amber wing worklight facing the pit
            box(p, vc, laser, sx + 0.22F, 1.48F, 1.41F, sx + 0.76F, 1.66F, 1.46F, LightTexture.FULL_BRIGHT,
                    working ? 255 : 180, working ? 228 : 140, working ? 132 : 76);
        }

        // C. Central Control Room — "ПУЛЬТОВАЯ" (x = -1.50..+1.50, y = 0.34..2.00, z = -1.48..+1.48)
        // Rear & inner side walls + floor + ceiling (leaving front recessed open for panoramic operator window!)
        box(p, vc, hull, -1.50F, 0.34F, -1.48F,  1.50F, 2.00F, -0.35F, light, 225, 232, 242); // Rear tech wall & electronics
        box(p, vc, hull, -1.50F, 0.34F, -0.35F,  1.50F, 0.92F,  1.48F, light, 235, 240, 248); // Lower front armor bulkhead
        box(p, vc, trim, -1.50F, 1.86F, -0.35F,  1.50F, 2.00F,  1.49F, light, 215, 224, 236); // Front visor brow / roof deck
        box(p, vc, trim, -1.50F, 0.92F,  1.32F, -1.34F, 1.86F,  1.48F, light, 210, 218, 228); // Left window pillar
        box(p, vc, trim,  1.34F, 0.92F,  1.32F,  1.50F, 1.86F,  1.48F, light, 210, 218, 228); // Right window pillar

        // Control Room Interior: Angled Control Console Desk + 3 Glowing Telemetry Monitors visible through front glass!
        box(p, vc, trim, -1.28F, 0.92F,  0.42F,  1.28F, 1.12F,  1.24F, light, 185, 196, 210); // Operator console desk
        box(p, vc, laser,-1.10F, 1.12F,  0.76F, -0.42F, 1.16F,  1.10F, LightTexture.FULL_BRIGHT, 72, 224, 255); // Left keypad glow
        box(p, vc, laser, 0.42F, 1.12F,  0.76F,  1.10F, 1.16F,  1.10F, LightTexture.FULL_BRIGHT, stR, stG, stB); // Right status keys
        // Triple glowing control room radar/quarry screens mounted on back wall inside cabin (z = -0.32..+0.02)
        box(p, vc, trim, -1.24F, 1.14F, -0.34F,  1.24F, 1.78F, -0.24F, light, 160, 170, 184);
        box(p, vc, scrn, -1.16F, 1.22F, -0.24F, -0.44F, 1.72F, -0.18F, LightTexture.FULL_BRIGHT, 255, 255, 255);
        box(p, vc, scrn, -0.36F, 1.20F, -0.24F,  0.36F, 1.74F, -0.18F, LightTexture.FULL_BRIGHT, 255, 255, 255);
        box(p, vc, scrn,  0.44F, 1.22F, -0.24F,  1.16F, 1.72F, -0.18F, LightTexture.FULL_BRIGHT, 255, 255, 255);
        // Overhead interior fluorescent cabin light bar
        box(p, vc, laser,-0.85F, 1.82F,  0.35F,  0.85F, 1.86F,  0.55F, LightTexture.FULL_BRIGHT, 224, 248, 255);
        // Panoramic armored front window glass (cutout-framed, crystal clear!)
        box(p, vc, glass,-1.34F, 0.92F,  1.41F,  1.34F, 1.86F,  1.46F, LightTexture.FULL_BRIGHT, 255, 255, 255);

        // Front lower status LED strip along the control bulkhead
        box(p, vc, laser,-1.20F, 0.62F,  1.47F,  1.20F, 0.72F,  1.50F, LightTexture.FULL_BRIGHT, stR, stG, stB);

        // D. Rear Service Wall Port Frames (z = -1.49): Left=RF Power Port, Center=2-Addon Bay, Right=Item/Fluid Output Port
        // Power Port frame at x = -1.42..-0.58, y = 1.08..1.92
        box(p, vc, trim, -1.42F, 1.08F, -1.505F, -0.58F, 1.92F, -1.46F, light, 210, 220, 232);
        box(p, vc, laser,-1.28F, 1.22F, -1.51F,  -0.72F, 1.78F, -1.49F, LightTexture.FULL_BRIGHT, 72, 228, 255);
        // Center Mini-Addon mounting bezel at x = -0.44..+0.44, y = 1.08..1.92
        box(p, vc, trim, -0.44F, 1.08F, -1.50F,   0.44F, 1.92F, -1.46F, light, 175, 185, 198);
        // Output Port frame at x = +0.58..+1.42, y = 1.08..1.92
        box(p, vc, trim,  0.58F, 1.08F, -1.505F,  1.42F, 1.92F, -1.46F, light, 210, 220, 232);
        box(p, vc, laser, 0.72F, 1.22F, -1.51F,   1.28F, 1.78F, -1.49F, LightTexture.FULL_BRIGHT, 255, 192, 62);

        // E. TOP ORE CONTAINER — "КОНТЕЙНЕР ДЛЯ РУД СВЕРХУ" (3x1x3, x = -1.48..+1.48, y = 2.00..2.98, z = -1.48..+1.48)
        // Reinforced bottom hopper floor
        box(p, vc, trim, -1.48F, 2.00F, -1.48F,  1.48F, 2.16F,  1.48F, light, 185, 194, 206);
        // 4 Thick Unified Container Walls (open recessed top bunker!)
        box(p, vc, hull, -1.48F, 2.16F,  1.26F,  1.48F, 2.94F,  1.48F, light, 235, 240, 248); // Front wall
        box(p, vc, hull, -1.48F, 2.16F, -1.48F,  1.48F, 2.94F, -1.26F, light, 235, 240, 248); // Rear wall
        box(p, vc, hull, -1.48F, 2.16F, -1.26F, -1.26F, 2.94F,  1.26F, light, 230, 236, 245); // Left wall
        box(p, vc, hull,  1.26F, 2.16F, -1.26F,  1.48F, 2.94F,  1.26F, light, 230, 236, 245); // Right wall
        // Hazard-striped reinforced upper bunker lip + 4 heavy corner stanchions
        box(p, vc, haz,  -1.50F, 2.86F,  1.24F,  1.50F, 2.99F,  1.50F, light, 250, 250, 250);
        box(p, vc, haz,  -1.50F, 2.86F, -1.50F,  1.50F, 2.99F, -1.24F, light, 250, 250, 250);
        box(p, vc, haz,  -1.50F, 2.86F, -1.24F, -1.24F, 2.99F,  1.24F, light, 250, 250, 250);
        box(p, vc, haz,   1.24F, 2.86F, -1.24F,  1.50F, 2.99F,  1.24F, light, 250, 250, 250);
        for (float px : new float[]{-1.50F, 1.32F}) {
            for (float pz : new float[]{-1.50F, 1.32F}) {
                box(p, vc, trim, px, 2.00F, pz, px + 0.18F, 3.01F, pz + 0.18F, light, 215, 224, 236);
            }
        }
        // Overhead steel intake gantry arch over the center of the Ore Container where the pipe dumps ore in!
        box(p, vc, trim, -1.42F, 2.98F, -0.14F, -1.24F, 3.32F,  0.14F, light, 210, 218, 228);
        box(p, vc, trim,  1.24F, 2.98F, -0.14F,  1.42F, 3.32F,  0.14F, light, 210, 218, 228);
        box(p, vc, trim, -1.42F, 3.24F, -0.16F,  1.42F, 3.38F,  0.16F, light, 228, 192, 72);
        // Intake hopper nozzle right under the gantry arch at (0, 2.98..3.32, 0)
        box(p, vc, trim, -0.28F, 2.96F, -0.28F,  0.28F, 3.32F,  0.28F, light, 200, 210, 222);

        // Ore Fill-Level Indicator Bar on Front Wall of Ore Container
        box(p, vc, trim, -0.92F, 2.38F,  1.475F,  0.92F, 2.60F,  1.505F, light, 110, 120, 134);
        if (fillPct > 0) {
            float barW = 1.76F * (fillPct / 100.0F);
            int fr = fillPct > 85 ? 255 : 96, fg = fillPct > 85 ? 92 : 236, fb = fillPct > 85 ? 64 : 148;
            box(p, vc, laser, -0.88F, 2.42F, 1.49F, -0.88F + barW, 2.56F, 1.515F, LightTexture.FULL_BRIGHT, fr, fg, fb);
        }

        // Dynamic Crushed Ore & Rock Mound inside the Top Ore Container (rises smoothly with buffer fill!)
        float moundH = fillPct > 0 ? (0.14F + 0.56F * (fillPct / 100.0F)) : 0.08F;
        box(p, vc, ore, -1.24F, 2.16F, -1.24F,  1.24F, 2.16F + moundH, 1.24F, light, 255, 255, 255);
        if (fillPct >= 15) {
            box(p, vc, ore, -0.84F, 2.16F + moundH, -0.84F, 0.84F, 2.16F + moundH + 0.14F, 0.84F, light, 255, 255, 255);
        }

        poseStack.popPose();
    }

    /** Thin articulated steel pipe running from the Top Ore Container nozzle directly to the descending Excavator! */
    private void renderUmbilicalPipe(PoseStack.Pose p, VertexConsumer vc, TextureAtlasSprite trim,
                                     TextureAtlasSprite laser, Direction front, Direction back,
                                     float cx, float cz, float descent, int light, boolean active) {
        // Starts directly at the center of the Top Ore Container (1 block behind Controller, y = 2.25 relative to Controller!)
        float sx = 0.5F + back.getStepX() * 1.0F;
        float sz = 0.5F + back.getStepZ() * 1.0F;
        float pipeY = 2.30F;   // Matches Top Ore Container gantry intake height (local y=3.30 -> world y=2.30 rel to ctrl)
        float rad = 0.13F;
        float glowRad = 0.055F;
        int gr = active ? 78 : 48, gg = active ? 236 : 138, gb = active ? 255 : 170;

        // Horizontal overhead conduit pipe running from Ore Container intake to pit center
        float hx0 = Math.min(sx, cx) - rad, hx1 = Math.max(sx, cx) + rad;
        float hz0 = Math.min(sz, cz) - rad, hz1 = Math.max(sz, cz) + rad;
        box(p, vc, trim, hx0, pipeY - rad, hz0, hx1, pipeY + rad, hz1, light, 195, 204, 216);
        box(p, vc, laser,
                Math.min(sx, cx) - glowRad, pipeY + rad - 0.02F, Math.min(sz, cz) - glowRad,
                Math.max(sx, cx) + glowRad, pipeY + rad + 0.02F, Math.max(sz, cz) + glowRad,
                LightTexture.FULL_BRIGHT, gr, gg, gb);

        // Yellow pipe flange joints every 3 blocks along the horizontal run
        int totalRun = RotaryExcavatorBlockEntity.PIT_CENTER_FORWARD + 1;
        for (int step = 2; step < totalRun; step += 3) {
            float fx = sx + front.getStepX() * step;
            float fz = sz + front.getStepZ() * step;
            float fr = rad + 0.06F;
            box(p, vc, trim, fx - fr, pipeY - fr, fz - fr, fx + fr, pipeY + fr, fz + fr, light, 228, 192, 72);
        }

        // Elbow junction above pit center + vertical telescoping drop pipe straight into Excavator central pedestal!
        float elbowR = rad + 0.07F;
        box(p, vc, trim, cx - elbowR, pipeY - elbowR, cz - elbowR, cx + elbowR, pipeY + elbowR, cz + elbowR, light, 228, 192, 72);

        float dropBotY = -1.0F - descent + 2.4F;
        if (dropBotY < pipeY) {
            box(p, vc, trim, cx - rad, dropBotY, cz - rad, cx + rad, pipeY, cz + rad, light, 195, 204, 216);
            box(p, vc, laser, cx - glowRad, dropBotY, cz - rad - 0.015F, cx + glowRad, pipeY, cz + rad + 0.015F,
                    LightTexture.FULL_BRIGHT, gr, gg, gb);
            box(p, vc, laser, cx - rad - 0.015F, dropBotY, cz - glowRad, cx + rad + 0.015F, pipeY, cz + glowRad,
                    LightTexture.FULL_BRIGHT, gr, gg, gb);
        }
    }

    private void renderCircularMarkers(RotaryExcavatorBlockEntity be, PoseStack.Pose p, VertexConsumer vc,
                                       TextureAtlasSprite laser, float cx, float cz) {
        float r = RotaryExcavatorBlockEntity.PIT_RADIUS + 0.45F;
        float surfY = -0.92F;
        float activeY = be.clientScanY() - be.getBlockPos().getY() + 0.05F;
        float th = 0.075F;

        drawCircleRing(p, vc, laser, cx, cz, r, surfY, th, 255, 198, 48);
        if (activeY < surfY - 0.5F) {
            drawCircleRing(p, vc, laser, cx, cz, r, activeY, th, 72, 236, 255);
        }

        float postTop = surfY + 3.0F;
        float postBot = Math.min(surfY, activeY);
        float[][] posts = {{cx + r, cz}, {cx - r, cz}, {cx, cz + r}, {cx, cz - r}};
        for (float[] pt : posts) {
            box(p, vc, laser, pt[0] - th, postBot, pt[1] - th, pt[0] + th, postTop, pt[1] + th,
                    LightTexture.FULL_BRIGHT, 255, 190, 48);
        }
    }

    private static void drawCircleRing(PoseStack.Pose p, VertexConsumer vc, TextureAtlasSprite s,
                                       float cx, float cz, float r, float y, float th, int cr, int cg, int cb) {
        int segs = 32;
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        int l = LightTexture.FULL_BRIGHT;
        float rIn = r - th, rOut = r + th;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * Math.PI * 2.0 / segs);
            float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            quad(p, vc,
                    cx + c0 * rIn,  y + th, cz + s0 * rIn,
                    cx + c0 * rOut, y + th, cz + s0 * rOut,
                    cx + c1 * rOut, y + th, cz + s1 * rOut,
                    cx + c1 * rIn,  y + th, cz + s1 * rIn,
                    0, 1, 0, u0, u1, v0, v1, l, cr, cg, cb);
            quad(p, vc,
                    cx + c0 * rOut, y + th, cz + s0 * rOut,
                    cx + c0 * rOut, y - th, cz + s0 * rOut,
                    cx + c1 * rOut, y - th, cz + s1 * rOut,
                    cx + c1 * rOut, y + th, cz + s1 * rOut,
                    c0, 0, s0, u0, u1, v0, v1, l, cr, cg, cb);
        }
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s,
                            float x0, float y0, float z0, float x1, float y1, float z1, int light, int r, int g, int b) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, 0, 1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, 0, -1, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 1, 0, 0, u0, u1, v0, v1, light, r, g, b);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, -1, 0, 0, u0, u1, v0, v1, light, r, g, b);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz, float u0, float u1, float v0, float v1,
                             int light, int r, int g, int b) {
        vc.addVertex(pose, ax, ay, az).setColor(r, g, b, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, bx, by, bz).setColor(r, g, b, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, cx, cy, cz).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, dx, dy, dz).setColor(r, g, b, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
