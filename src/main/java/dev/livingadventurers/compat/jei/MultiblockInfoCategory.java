package dev.livingadventurers.compat.jei;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.livingadventurers.LivingAdventurers;
import dev.livingadventurers.ModRegistry;
import dev.livingadventurers.abyss.AbyssRegistry;
import dev.livingadventurers.industry.IndustryRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive Visual 3D JEI Multiblock Guide:
 * Renders real 3D isometric blocks of each multiblock rotating smoothly and auto-stepping layer-by-layer
 * (Full 3D view -> Layer 1 -> Layer 2 -> ... -> Top Layer) alongside the exact required block list.
 */
public final class MultiblockInfoCategory implements IRecipeCategory<MultiblockInfoCategory.Entry> {
    public record BlockVoxel(int x, int y, int z, BlockState state) {}

    public record Entry(String id, ItemStack mainBlock, List<ItemStack> parts,
                        List<BlockVoxel> voxels, int sizeX, int sizeY, int sizeZ, String sizeLabel) {}

    public static final RecipeType<Entry> TYPE =
            RecipeType.create(LivingAdventurers.MOD_ID, "multiblocks", Entry.class);
    private static final int W = 166, H = 128;

    private final IDrawable icon;

    public MultiblockInfoCategory(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()));
    }

    public static List<Entry> createEntries() {
        return List.of(
                buildSingularityReactor(),
                buildAtomicAssembler(),
                buildCoreFurnace(),
                buildVacuumPress(),
                buildThermalTurbine(),
                buildInductionPad(),
                buildRotaryExcavator(),
                buildIndustrialSolar(),
                buildHelioCollector()
        );
    }

    private static Entry buildSingularityReactor() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState casing = IndustryRegistry.REACTOR_CASING.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.REACTOR_CONTROLLER.get().defaultBlockState();
        BlockState port = IndustryRegistry.REACTOR_POWER_PORT.get().defaultBlockState();
        BlockState stab = IndustryRegistry.SINGULARITY_STABILIZER.get().defaultBlockState();
        BlockState flux = AbyssRegistry.ABYSSAL_FLUX.get().defaultBlockState();
        BlockState graph = IndustryRegistry.GRAPHITE_BLOCK.get().defaultBlockState();
        BlockState cooling = IndustryRegistry.GRAPHENE_BLOCK.get().defaultBlockState();

        for (int y = 0; y < 7; y++) {
            for (int x = 0; x < 7; x++) {
                for (int z = 0; z < 7; z++) {
                    boolean bx = (x == 0 || x == 6), by = (y == 0 || y == 6), bz = (z == 0 || z == 6);
                    int edges = (bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0);
                    if (edges >= 2) {
                        v.add(new BlockVoxel(x, y, z, casing));
                    } else if (edges == 1) {
                        if (by) {
                            v.add(new BlockVoxel(x, y, z, casing));
                        } else if (z == 0 && x == 3 && y == 1) {
                            v.add(new BlockVoxel(x, y, z, ctrl));
                        } else if (z == 6 && x == 3 && y == 1) {
                            v.add(new BlockVoxel(x, y, z, port));
                        } else {
                            v.add(new BlockVoxel(x, y, z, glass));
                        }
                    } else if (y == 3) {
                        // Show clean sample balanced active core on middle layer y = 3
                        if ((x == 2 || x == 4) && (z == 2 || z == 4)) v.add(new BlockVoxel(x, y, z, stab));
                        else if (x == 3 && z == 3) v.add(new BlockVoxel(x, y, z, cooling));
                        else if ((x == 3 && (z == 2 || z == 4)) || (z == 3 && (x == 2 || x == 4))) v.add(new BlockVoxel(x, y, z, flux));
                    } else if (y == 2 && (x == 2 || x == 4) && (z == 2 || z == 4)) {
                        v.add(new BlockVoxel(x, y, z, graph));
                    } else if (y == 4 && (x == 2 || x == 4) && (z == 2 || z == 4)) {
                        v.add(new BlockVoxel(x, y, z, cooling));
                    }
                }
            }
        }
        return new Entry("singularity_reactor",
                new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.REACTOR_CONTROLLER_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.REACTOR_POWER_PORT_ITEM.get(), 2),
                        new ItemStack(IndustryRegistry.REACTOR_CASING_ITEM.get(), 64),
                        new ItemStack(IndustryRegistry.TUNGSTEN_GLASS_ITEM.get(), 64),
                        new ItemStack(IndustryRegistry.SINGULARITY_STABILIZER_ITEM.get(), 4),
                        new ItemStack(IndustryRegistry.GRAPHENE_BLOCK_ITEM.get(), 5)
                ),
                v, 7, 7, 7, "7x7x7");
    }

    private static Entry buildAtomicAssembler() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.ATOMIC_ASSEMBLER.get().defaultBlockState();
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    boolean edgeX = (x == 0 || x == 3), edgeZ = (z == 0 || z == 3);
                    if (y == 0) {
                        v.add(new BlockVoxel(x, y, z, (x == 1 && z == 0) ? ctrl : frame));
                    } else if (y == 3) {
                        v.add(new BlockVoxel(x, y, z, frame));
                    } else if (edgeX && edgeZ) {
                        v.add(new BlockVoxel(x, y, z, frame));
                    } else if (edgeX ^ edgeZ) {
                        v.add(new BlockVoxel(x, y, z, glass));
                    }
                }
            }
        }
        return new Entry("atomic_assembler",
                new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.ATOMIC_ASSEMBLER_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.HEAVY_MACHINE_FRAME_ITEM.get(), 39),
                        new ItemStack(IndustryRegistry.TUNGSTEN_GLASS_ITEM.get(), 16),
                        new ItemStack(IndustryRegistry.BLUEPRINT_WORKBENCH_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.POLYMERIZER_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.ADDON_SPEED_ITEM.get(), 4)
                ),
                v, 4, 4, 4, "4x4x4");
    }

    private static Entry buildCoreFurnace() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState core = ModRegistry.FLAME_CORE_BLOCK.get().defaultBlockState();
        BlockState casing = ModRegistry.CORE_FURNACE_CASING.get().defaultBlockState();
        BlockState maw = ModRegistry.CORE_FURNACE.get().defaultBlockState();
        BlockState cruc = IndustryRegistry.FURNACE_CRUCIBLE.get().defaultBlockState();
        BlockState volc = ModRegistry.FURNACE_VOLCANO.get().defaultBlockState();
        BlockState vent = ModRegistry.FURNACE_HEAT_VENT.get().defaultBlockState();
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    if (y == 0) {
                        v.add(new BlockVoxel(x, y, z, core));
                    } else if (y == 2 && x == 1 && z == 0) {
                        v.add(new BlockVoxel(x, y, z, maw));
                    } else if (y == 2 && x == 1 && z == 1) {
                        v.add(new BlockVoxel(x, y, z, cruc));
                    } else if (y == 3 && x == 1 && z == 1) {
                        v.add(new BlockVoxel(x, y, z, volc));
                    } else if (y == 4 && x == 1 && z == 1) {
                        v.add(new BlockVoxel(x, y, z, vent));
                    } else {
                        v.add(new BlockVoxel(x, y, z, casing));
                    }
                }
            }
        }
        return new Entry("core_furnace",
                new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get()),
                List.of(
                        new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get(), 1),
                        new ItemStack(ModRegistry.CORE_FURNACE_CASING_ITEM.get(), 32),
                        new ItemStack(IndustryRegistry.FURNACE_CRUCIBLE_ITEM.get(), 1),
                        new ItemStack(ModRegistry.FURNACE_VOLCANO_ITEM.get(), 1),
                        new ItemStack(ModRegistry.FURNACE_HEAT_VENT_ITEM.get(), 1),
                        new ItemStack(ModRegistry.FLAME_CORE_BLOCK_ITEM.get(), 9)
                ),
                v, 3, 5, 3, "3x3x4 (+Ядра)");
    }

    private static Entry buildVacuumPress() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState casing = AbyssRegistry.PRESS_CASING.get().defaultBlockState();
        BlockState ped = AbyssRegistry.PRESS_PEDESTAL.get().defaultBlockState();
        BlockState ctrl = AbyssRegistry.PRESS_CONTROLLER.get().defaultBlockState();
        BlockState bat = AbyssRegistry.PRESS_BATTERY.get().defaultBlockState();
        BlockState flux = AbyssRegistry.ABYSSAL_FLUX.get().defaultBlockState();
        BlockState conv = IndustryRegistry.FLUX_CONVEYOR.get().defaultBlockState();
        for (int y = 0; y < 5; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    boolean center = (x == 1 && z == 1);
                    boolean corner = (x != 1 && z != 1);
                    if (y == 0) {
                        v.add(new BlockVoxel(x, y, z, center ? ped : casing));
                    } else if (y == 1 && corner) {
                        if (x == 0 && z == 0) v.add(new BlockVoxel(x, y, z, ctrl));
                        else if (x == 2 && z == 0) v.add(new BlockVoxel(x, y, z, bat));
                        else v.add(new BlockVoxel(x, y, z, casing));
                    } else if (y == 2 && corner) {
                        v.add(new BlockVoxel(x, y, z, casing));
                    } else if (y == 3) {
                        if (center) v.add(new BlockVoxel(x, y, z, conv));
                        else if (corner) v.add(new BlockVoxel(x, y, z, casing));
                        else v.add(new BlockVoxel(x, y, z, flux));
                    } else if (y == 4) {
                        v.add(new BlockVoxel(x, y, z, casing));
                    }
                }
            }
        }
        return new Entry("vacuum_press",
                new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get()),
                List.of(
                        new ItemStack(AbyssRegistry.PRESS_CONTROLLER_ITEM.get(), 1),
                        new ItemStack(AbyssRegistry.PRESS_PEDESTAL_ITEM.get(), 1),
                        new ItemStack(AbyssRegistry.PRESS_BATTERY_ITEM.get(), 1),
                        new ItemStack(AbyssRegistry.PRESS_CASING_ITEM.get(), 26),
                        new ItemStack(AbyssRegistry.FLUX_BUCKET.get(), 4),
                        new ItemStack(IndustryRegistry.FLUX_CONVEYOR_ITEM.get(), 1)
                ),
                v, 3, 5, 3, "3x5x3");
    }

    private static Entry buildThermalTurbine() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState casing = ModRegistry.CORE_FURNACE_CASING.get().defaultBlockState();
        BlockState vent = ModRegistry.FURNACE_HEAT_VENT.get().defaultBlockState();
        BlockState turb = IndustryRegistry.THERMAL_TURBINE.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                v.add(new BlockVoxel(x, 0, z, (x == 1 && z == 1) ? vent : casing));
            }
        }
        v.add(new BlockVoxel(1, 1, 1, turb));
        return new Entry("thermal_turbine",
                new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.THERMAL_TURBINE_ITEM.get(), 1),
                        new ItemStack(ModRegistry.FURNACE_HEAT_VENT_ITEM.get(), 1),
                        new ItemStack(ModRegistry.CORE_FURNACE_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.CUPROSILVER_CABLE_ITEM.get(), 4)
                ),
                v, 3, 2, 3, "Над печью");
    }

    private static Entry buildInductionPad() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState pad = IndustryRegistry.INDUCTION_PAD.get().defaultBlockState();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                v.add(new BlockVoxel(x, 0, z, pad));
            }
        }
        return new Entry("induction_pad",
                new ItemStack(IndustryRegistry.INDUCTION_PAD_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.INDUCTION_PAD_ITEM.get(), 4),
                        new ItemStack(IndustryRegistry.SUPERCONDUCTOR_CABLE_ITEM.get(), 4)
                ),
                v, 2, 1, 2, "2x2x1");
    }

    private static Entry buildRotaryExcavator() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState casing = IndustryRegistry.EXCAVATOR_CASING.get().defaultBlockState();
        BlockState glass = IndustryRegistry.TUNGSTEN_GLASS.get().defaultBlockState();
        BlockState ctrl = IndustryRegistry.EXCAVATOR_CONTROLLER.get().defaultBlockState();
        BlockState pPort = IndustryRegistry.EXCAVATOR_POWER_PORT.get().defaultBlockState();
        BlockState oPort = IndustryRegistry.EXCAVATOR_OUTPUT_PORT.get().defaultBlockState();
        for (int y = 0; y <= 2; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (y == 0) {
                        v.add(new BlockVoxel(x, y, z, (x == 0 || x == 4) ? frame : casing));
                    } else if (y == 1) {
                        if (x == 2 && z == 0) v.add(new BlockVoxel(x, y, z, ctrl));
                        else if ((x == 1 || x == 3) && z == 0) v.add(new BlockVoxel(x, y, z, glass));
                        else if (x == 1 && z == 2) v.add(new BlockVoxel(x, y, z, pPort));
                        else if (x == 3 && z == 2) v.add(new BlockVoxel(x, y, z, oPort));
                        else v.add(new BlockVoxel(x, y, z, casing));
                    } else if (x >= 1 && x <= 3) {
                        v.add(new BlockVoxel(x, y, z, casing));
                    }
                }
            }
        }
        return new Entry("rotary_excavator",
                new ItemStack(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.EXCAVATOR_CONTROLLER_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.EXCAVATOR_CASING_ITEM.get(), 27),
                        new ItemStack(IndustryRegistry.HEAVY_MACHINE_FRAME_ITEM.get(), 6),
                        new ItemStack(IndustryRegistry.TUNGSTEN_GLASS_ITEM.get(), 2),
                        new ItemStack(IndustryRegistry.EXCAVATOR_POWER_PORT_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.EXCAVATOR_OUTPUT_PORT_ITEM.get(), 1)
                ),
                v, 5, 3, 3, "5x3x3");
    }

    private static Entry buildIndustrialSolar() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.STEEL_MACHINE_FRAME.get().defaultBlockState();
        BlockState s = IndustryRegistry.INDUSTRIAL_SOLAR.get().defaultBlockState();
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                v.add(new BlockVoxel(x, 0, z, frame));
                v.add(new BlockVoxel(x, 1, z, s));
            }
        }
        return new Entry("industrial_solar",
                new ItemStack(IndustryRegistry.INDUSTRIAL_SOLAR_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.INDUSTRIAL_SOLAR_ITEM.get(), 4),
                        new ItemStack(IndustryRegistry.STEEL_MACHINE_FRAME_ITEM.get(), 4),
                        new ItemStack(IndustryRegistry.CHROMENICKEL_CABLE_ITEM.get(), 4)
                ),
                v, 2, 2, 2, "2x2x2");
    }

    private static Entry buildHelioCollector() {
        List<BlockVoxel> v = new ArrayList<>();
        BlockState frame = IndustryRegistry.HEAVY_MACHINE_FRAME.get().defaultBlockState();
        BlockState mod = IndustryRegistry.HELIO_COLLECTOR.get().defaultBlockState();
        BlockState core = IndustryRegistry.HELIO_CORE.get().defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                v.add(new BlockVoxel(x, 0, z, frame));
                v.add(new BlockVoxel(x, 1, z, (x == 1 && z == 1) ? core : mod));
            }
        }
        return new Entry("helio_collector",
                new ItemStack(IndustryRegistry.HELIO_CORE_ITEM.get()),
                List.of(
                        new ItemStack(IndustryRegistry.HELIO_CORE_ITEM.get(), 1),
                        new ItemStack(IndustryRegistry.HELIO_COLLECTOR_ITEM.get(), 8),
                        new ItemStack(IndustryRegistry.HEAVY_MACHINE_FRAME_ITEM.get(), 9),
                        new ItemStack(IndustryRegistry.SUPERCONDUCTOR_CABLE_ITEM.get(), 4)
                ),
                v, 3, 2, 3, "3x2x3");
    }

    @Override public RecipeType<Entry> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.livingadventurers.multiblocks"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return W; }
    @Override public int getHeight() { return H; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry entry, IFocusGroup focuses) {
        // Right-side 2x3 column of required blocks with exact counts
        int[][] pos = {{116, 26}, {138, 26}, {116, 48}, {138, 48}, {116, 70}, {138, 70}};
        for (int i = 0; i < Math.min(6, entry.parts().size()); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, pos[i][0], pos[i][1]).addItemStack(entry.parts().get(i));
        }
    }

    @Override
    public void draw(Entry entry, IRecipeSlotsView view, GuiGraphics g, double mouseX, double mouseY) {
        g.fill(0, 0, W, H, 0xFF141820);
        // 3D viewport box on the left (104 x 96)
        g.fill(4, 20, 108, 114, 0xFF0C1018);
        g.fill(5, 21, 107, 113, 0xFF1A2230);

        int[][] pos = {{115, 25}, {137, 25}, {115, 47}, {137, 47}, {115, 69}, {137, 69}};
        for (int i = 0; i < Math.min(6, entry.parts().size()); i++) {
            CoreSmeltingCategory.drawSlotBg(g, pos[i][0], pos[i][1]);
        }

        var font = Minecraft.getInstance().font;
        g.drawString(font, Component.translatable("jei.livingadventurers.mb." + entry.id() + ".title"), 6, 6, 0xFFFFD86A, false);
        g.drawString(font, entry.sizeLabel(), 115, 10, 0xFF7BE8FF, false);

        // Smooth cycle: 3.5s full 3D view, then 1.8s per horizontal layer (building up layer-by-layer!)
        long ms = System.currentTimeMillis();
        int totalPhases = 1 + entry.sizeY();
        int cycleMs = 3500 + entry.sizeY() * 1800;
        int curMs = (int) (ms % cycleMs);
        int showUpToY;
        Component layerText;
        if (curMs < 3500) {
            showUpToY = entry.sizeY() - 1;
            layerText = Component.translatable("jei.livingadventurers.mb.all_layers", entry.sizeY());
        } else {
            showUpToY = Math.min(entry.sizeY() - 1, (curMs - 3500) / 1800);
            layerText = Component.translatable("jei.livingadventurers.mb.layer_n", showUpToY + 1, entry.sizeY());
        }

        g.drawString(font, layerText, 8, 117, 0xFF7BE8FF, false);
        g.drawWordWrap(font, Component.translatable("jei.livingadventurers.mb." + entry.id() + ".short"), 114, 92, 50, 0xFF9FB0C2);

        // Render real 3D isometric rotating multiblock!
        float angle = (ms % 12000L) / 12000.0F * 360.0F;
        int maxDim = Math.max(entry.sizeX(), Math.max(entry.sizeY(), entry.sizeZ()));
        float scale = 60.0F / (maxDim * 1.45F);

        RenderSystem.enableDepthTest();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(56.0F, 70.0F, 150.0F);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(26.0F));
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(-entry.sizeX() * 0.5F, -entry.sizeY() * 0.5F, -entry.sizeZ() * 0.5F);

        Lighting.setupFor3DItems();
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        var brd = Minecraft.getInstance().getBlockRenderer();
        for (BlockVoxel b : entry.voxels()) {
            if (b.y() > showUpToY) continue;
            pose.pushPose();
            pose.translate(b.x(), b.y(), b.z());
            brd.renderSingleBlock(b.state(), pose, buf, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        buf.endBatch();
        pose.popPose();
    }
}
