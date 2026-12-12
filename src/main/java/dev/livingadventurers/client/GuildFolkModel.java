package dev.livingadventurers.client;

import dev.livingadventurers.LivingAdventurers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** One humanoid rig with per-class and per-role accessories; the look decides which parts are shown. */
public class GuildFolkModel<T extends Mob> extends HumanoidModel<T> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(LivingAdventurers.id("guild_folk"), "main");
    private static final String[] PARTS = {"beard", "head", "hat_brim", "head", "hat_crown", "head", "hat_band", "head", "cone1", "head", "cone2", "head", "cone3", "head", "cap_base", "head", "board", "head", "tassel", "head", "hood_back", "head", "hood_top", "head", "hood_l", "head", "hood_r", "head", "mask", "head", "goggle_band", "head", "lens_l", "head", "lens_r", "head", "mitre1", "head", "mitre2", "head", "crest", "head", "horn_l", "head", "horn_r", "head", "feather", "head", "collar", "body", "chest_plate", "body", "tabard_f", "body", "tabard_b", "body", "stole_l", "body", "stole_r", "body", "apron", "body", "medal", "body", "belt", "body", "buckle", "body", "pouch_r", "body", "pouch_l", "body", "vial_belt", "body", "vial_1", "body", "vial_2", "body", "vial_3", "body", "backpack", "body", "bedroll", "body", "quiver", "body", "arrows", "body", "lute_body", "body", "lute_neck", "body", "book", "body", "cape", "body", "skirt", "body", "hammer_h", "body", "hammer_head", "body", "dagger_r", "body", "dagger_l", "body", "badge_0", "body", "badge_1", "body", "badge_2", "body", "badge_3", "body", "badge_4", "body", "badge_5", "body", "badge_6", "body", "badge_7", "body", "pauldron_r", "right_arm", "epaulette_r", "right_arm", "spike_r", "right_arm", "cuff_r", "right_arm", "pauldron_l", "left_arm", "epaulette_l", "left_arm", "spike_l", "left_arm", "cuff_l", "left_arm"};
    private static final Set<String> HEAD = Set.of("beard", "hat_brim", "hat_crown", "hat_band", "cone1", "cone2", "cone3", "cap_base", "board", "tassel", "hood_back", "hood_top", "hood_l", "hood_r", "mask", "goggle_band", "lens_l", "lens_r", "mitre1", "mitre2", "crest", "horn_l", "horn_r", "feather");
    private static final Set<String> CHEST = Set.of("collar", "chest_plate", "tabard_f", "tabard_b", "stole_l", "stole_r", "medal", "vial_belt", "vial_1", "vial_2", "vial_3", "apron", "badge_0", "badge_1", "badge_2", "badge_3", "badge_4", "badge_5", "badge_6", "badge_7");

    public enum Look {
    WARRIOR(new String[] {"pauldron_r", "pauldron_l", "chest_plate", "cape", "belt", "buckle", "pouch_r", "cuff_r", "cuff_l"}),
    ARCHER(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "quiver", "arrows", "belt", "buckle", "pouch_l", "cuff_r", "cuff_l"}),
    MAGE(new String[] {"hat_brim", "cone1", "cone2", "cone3", "skirt", "belt", "buckle", "book", "collar"}),
    PALADIN(new String[] {"crest", "pauldron_r", "pauldron_l", "tabard_f", "tabard_b", "cape", "belt", "buckle", "cuff_r", "cuff_l"}),
    PRIEST(new String[] {"mitre1", "mitre2", "stole_l", "stole_r", "skirt", "book", "medal", "collar"}),
    ASSASSIN(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "mask", "dagger_r", "dagger_l", "belt", "buckle", "cuff_r", "cuff_l"}),
    BARD(new String[] {"cap_base", "feather", "collar", "lute_body", "lute_neck", "belt", "buckle", "pouch_r"}),
    DARK_MAGE(new String[] {"horn_l", "horn_r", "spike_r", "spike_l", "skirt", "cape", "belt", "cuff_r", "cuff_l"}),
    BERSERKER(new String[] {"horn_l", "horn_r", "pauldron_r", "pauldron_l", "spike_r", "spike_l", "belt", "buckle", "cuff_r", "cuff_l"}),
    WITCHER(new String[] {"pauldron_r", "cape", "belt", "buckle", "pouch_r", "pouch_l", "vial_belt", "vial_1", "vial_2", "dagger_l", "cuff_r", "cuff_l"}),
    AIR_MAGE(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "feather", "cape", "belt", "book", "collar"}),
    WATER_MAGE(new String[] {"hat_brim", "cone1", "cone2", "skirt", "belt", "buckle", "book", "collar"}),
    EARTH_MAGE(new String[] {"hat_brim", "hat_crown", "hat_band", "pauldron_r", "pauldron_l", "skirt", "belt", "buckle", "book"}),
    FIRE_MAGE(new String[] {"hat_brim", "cone1", "cone2", "cone3", "skirt", "cape", "belt", "buckle", "book", "collar"}),
    FROST_MAGE(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "skirt", "cape", "belt", "buckle", "book", "collar"}),
    ARCANE_MAGE(new String[] {"hat_brim", "cone1", "cone2", "cone3", "skirt", "belt", "buckle", "book", "collar"}),
    LIGHTNING_MAGE(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "spike_r", "spike_l", "skirt", "cape", "belt", "book", "collar"}),
    GUILDMASTER(new String[] {"hat_brim", "hat_crown", "hat_band", "beard", "collar", "epaulette_r", "epaulette_l", "medal", "skirt", "belt", "buckle"}),
    TRADER(new String[] {"cap_base", "feather", "collar", "backpack", "bedroll", "pouch_r", "pouch_l", "belt", "buckle"}),
    SMITH(new String[] {"goggle_band", "lens_l", "lens_r", "beard", "apron", "cuff_r", "cuff_l", "hammer_h", "hammer_head", "belt", "buckle"}),
    ALCHEMIST(new String[] {"hood_back", "hood_top", "hood_l", "hood_r", "goggle_band", "lens_l", "lens_r", "vial_belt", "vial_1", "vial_2", "vial_3", "cuff_r", "cuff_l", "pouch_l"}),
    SCHOLAR(new String[] {"board", "cap_base", "tassel", "beard", "collar", "skirt", "book", "belt"});

        final Set<String> parts;

        Look(String[] parts) {
            this.parts = Set.of(parts);
        }
    }

    private final Map<String, ModelPart> accessories = new HashMap<>();
    private Look look = Look.WARRIOR;
    private int badge = -1;

    public GuildFolkModel(ModelPart root) {
        super(root);
        hat.visible = false;
        for (int i = 0; i < PARTS.length; i += 2) {
            ModelPart parent = switch (PARTS[i + 1]) {
                case "head" -> head;
                case "body" -> body;
                case "right_arm" -> rightArm;
                default -> leftArm;
            };
            accessories.put(PARTS[i], parent.getChild(PARTS[i]));
        }
    }

    /** badgeRank is the rank ordinal for the chest badge, or -1 for none. */
    public void configure(Look look, int badgeRank) {
        this.look = look;
        this.badge = badgeRank;
    }

    private static void add(PartDefinition parent, String name, int u, int v, float x, float y, float z, float w, float h, float d) {
        parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.ZERO);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        PartDefinition body = root.getChild("body");
        PartDefinition right_arm = root.getChild("right_arm");
        PartDefinition left_arm = root.getChild("left_arm");
        add(head, "beard", 130, 18, -3F, -3F, -5F, 6F, 4F, 1F);
        add(head, "hat_brim", 64, 0, -6F, -9F, -6F, 12F, 1F, 12F);
        add(head, "hat_crown", 64, 14, -4F, -13F, -4F, 8F, 4F, 8F);
        add(head, "hat_band", 187, 0, -5F, -11F, -5F, 10F, 1F, 10F);
        add(head, "cone1", 97, 18, -4F, -12F, -4F, 8F, 3F, 8F);
        add(head, "cone2", 129, 39, -3F, -15F, -3F, 6F, 3F, 6F);
        add(head, "cone3", 142, 58, -2F, -18F, -1F, 4F, 3F, 4F);
        add(head, "cap_base", 220, 24, -4F, -10F, -4F, 8F, 2F, 8F);
        add(head, "board", 187, 12, -5F, -11F, -5F, 10F, 1F, 10F);
        add(head, "tassel", 184, 63, 5F, -10F, -1F, 1F, 4F, 1F);
        add(head, "hood_back", 228, 0, -5F, -9F, 1F, 10F, 10F, 4F);
        add(head, "hood_top", 146, 13, -5F, -9F, -5F, 10F, 1F, 10F);
        add(head, "hood_l", 154, 42, 4F, -8F, -4F, 1F, 9F, 6F);
        add(head, "hood_r", 64, 43, -5F, -8F, -4F, 1F, 9F, 6F);
        add(head, "mask", 64, 59, -4F, -3F, -5F, 8F, 3F, 1F);
        add(head, "goggle_band", 146, 0, -5F, -7F, -5F, 10F, 2F, 10F);
        add(head, "lens_l", 97, 14, 1F, -7F, -6F, 3F, 2F, 1F);
        add(head, "lens_r", 231, 48, -4F, -7F, -6F, 3F, 2F, 1F);
        add(head, "mitre1", 187, 24, -4F, -11F, -4F, 8F, 3F, 8F);
        add(head, "mitre2", 129, 49, -3F, -13F, -3F, 6F, 2F, 6F);
        add(head, "crest", 220, 35, -1F, -12F, -4F, 2F, 4F, 8F);
        add(head, "horn_l", 207, 59, 3F, -12F, -2F, 2F, 5F, 2F);
        add(head, "horn_r", 216, 59, -5F, -12F, -2F, 2F, 5F, 2F);
        add(head, "feather", 116, 30, 2F, -15F, 0F, 1F, 5F, 3F);
        add(body, "collar", 83, 30, -5F, -1F, -3F, 10F, 2F, 6F);
        add(body, "chest_plate", 231, 52, -4F, 0F, -3F, 8F, 7F, 1F);
        add(body, "tabard_f", 241, 35, -3F, 0F, -3F, 6F, 15F, 1F);
        add(body, "tabard_b", 174, 36, -3F, 0F, 2F, 6F, 15F, 1F);
        add(body, "stole_l", 250, 52, 1F, 0F, -3F, 2F, 14F, 1F);
        add(body, "stole_r", 159, 58, -3F, 0F, -3F, 2F, 14F, 1F);
        add(body, "apron", 155, 25, -4F, 3F, -3F, 8F, 15F, 1F);
        add(body, "medal", 225, 61, -2F, 2F, -3F, 4F, 3F, 1F);
        add(body, "belt", 228, 15, -4F, 9F, -3F, 8F, 2F, 6F);
        add(body, "buckle", 106, 14, -1F, 9F, -4F, 2F, 2F, 1F);
        add(body, "pouch_r", 83, 59, -6F, 9F, -1F, 2F, 3F, 3F);
        add(body, "pouch_l", 94, 59, 4F, 9F, -1F, 2F, 3F, 3F);
        add(body, "vial_belt", 189, 36, -4F, 2F, -3F, 8F, 2F, 6F);
        add(body, "vial_1", 49, 64, -3F, 4F, -4F, 1F, 2F, 1F);
        add(body, "vial_2", 54, 64, -1F, 4F, -4F, 1F, 2F, 1F);
        add(body, "vial_3", 59, 64, 1F, 4F, -4F, 1F, 2F, 1F);
        add(body, "backpack", 130, 25, -4F, 1F, 2F, 8F, 9F, 4F);
        add(body, "bedroll", 169, 56, -5F, -2F, 3F, 10F, 3F, 3F);
        add(body, "quiver", 196, 56, -1F, 0F, 2F, 3F, 9F, 2F);
        add(body, "arrows", 236, 61, -1F, -2F, 2F, 3F, 2F, 2F);
        add(body, "lute_body", 125, 58, -3F, 4F, 2F, 6F, 7F, 2F);
        add(body, "lute_neck", 118, 59, -1F, -3F, 2F, 2F, 7F, 1F);
        add(body, "book", 174, 25, 4F, 8F, -2F, 2F, 4F, 4F);
        add(body, "cape", 64, 27, -4F, 0F, 2F, 8F, 14F, 1F);
        add(body, "skirt", 113, 0, -5F, 10F, -3F, 10F, 11F, 6F);
        add(body, "hammer_h", 125, 30, -6F, 7F, 0F, 1F, 6F, 1F);
        add(body, "hammer_head", 105, 59, -7F, 6F, -1F, 3F, 2F, 3F);
        add(body, "dagger_r", 169, 42, -6F, 8F, -2F, 1F, 5F, 1F);
        add(body, "dagger_l", 169, 49, 5F, 8F, -2F, 1F, 5F, 1F);
        add(body, "badge_0", 189, 63, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_1", 0, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_2", 7, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_3", 14, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_4", 21, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_5", 28, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_6", 35, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(body, "badge_7", 42, 64, 1F, 1F, -3F, 2F, 2F, 1F);
        add(right_arm, "pauldron_r", 83, 39, -4F, -3F, -3F, 5F, 4F, 6F);
        add(right_arm, "epaulette_r", 79, 50, -4F, -3F, -3F, 5F, 2F, 6F);
        add(right_arm, "spike_r", 166, 63, -3F, -6F, -1F, 2F, 3F, 2F);
        add(right_arm, "cuff_r", 189, 45, -4F, 5F, -3F, 5F, 5F, 5F);
        add(left_arm, "pauldron_l", 106, 39, -1F, -3F, -3F, 5F, 4F, 6F);
        add(left_arm, "epaulette_l", 102, 50, -1F, -3F, -3F, 5F, 2F, 6F);
        add(left_arm, "spike_l", 175, 63, 0F, -6F, -1F, 2F, 3F, 2F);
        add(left_arm, "cuff_l", 210, 48, -1F, 5F, -3F, 5F, 5F, 5F);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        boolean helmet = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        boolean chest = !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        for (Map.Entry<String, ModelPart> entry : accessories.entrySet()) {
            String name = entry.getKey();
            boolean show;
            if (name.startsWith("badge_")) show = badge >= 0 && name.equals("badge_" + badge);
            else show = look.parts.contains(name);
            if (helmet && HEAD.contains(name)) show = false;
            if (chest && CHEST.contains(name)) show = false;
            entry.getValue().visible = show;
        }
        float swing = Math.min(1.0F, limbSwingAmount);
        ModelPart cape = accessories.get("cape");
        cape.xRot = 0.06F + swing * 0.55F + (float) Math.sin(ageInTicks * 0.06F) * 0.02F;
        ModelPart skirt = accessories.get("skirt");
        skirt.xRot = swing * 0.12F * (float) Math.sin(limbSwing * 0.6662F);
    }
}
