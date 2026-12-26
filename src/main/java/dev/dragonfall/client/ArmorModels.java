package dev.dragonfall.client;

import dev.dragonfall.Armor;
import dev.dragonfall.Dragonfall;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

/** Netherite-shaped armour plus per-set crests, horns, pauldrons and capes. One model per slot. */
public final class ArmorModels {
    private static CubeListBuilder horn() { return CubeListBuilder.create().texOffs(0, 32); }
    private static CubeListBuilder trim() { return CubeListBuilder.create().texOffs(0, 48); }

    private static HumanoidModel<HumanoidRenderState> build(Armor.Set set, EquipmentSlot slot) {
        boolean legs = slot == EquipmentSlot.LEGS;
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(legs ? 0.5f : 1.0f), 0);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        List<String> keep = switch (slot) {
            case HEAD -> List.of("head");
            case CHEST -> List.of("body", "right_arm", "left_arm");
            case LEGS -> List.of("body", "right_leg", "left_leg");
            default -> List.of("right_leg", "left_leg");
        };
        if (slot == EquipmentSlot.HEAD) for (int s = -1; s <= 1; s += 2) {
            String n = "horn" + s;
            switch (set) {
                case DRAGONBONE -> head.addOrReplaceChild(n, horn().addBox(-1, -1, 0, 2, 2, 8), PartPose.offsetAndRotation(s * 4.5f, -7, -1, 0.4f, s * 0.35f, 0));
                case ASHEN -> head.addOrReplaceChild(n, horn().addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(s * 4, -8, -1, -0.4f, 0, s * 0.4f));
                case FROST -> head.addOrReplaceChild(n, horn().addBox(-0.5f, -6, -0.5f, 1, 6, 1).addBox(s * 2 - 0.5f, -4, -0.5f, 1, 4, 1), PartPose.offset(s * 2, -8.5f, -3));
                case STORM -> head.addOrReplaceChild(n, horn().addBox(-0.5f, -3, 0, 1, 4, 10), PartPose.offsetAndRotation(s * 5.5f, -4, -2, 0.25f, s * 0.15f, 0));
                case MOSS -> head.addOrReplaceChild(n, horn().addBox(-1, -5, -1, 2, 5, 2).addBox(s - 1, -7, -1, 2, 2, 2), PartPose.offsetAndRotation(s * 5, -6, 0, 0, 0, s * 0.7f));
                case SAND -> head.addOrReplaceChild(n, horn().addBox(-0.5f, -5, -0.5f, 1, 5, 4), PartPose.offsetAndRotation(s * 5.2f, -5, -1, -0.5f, 0, s * 0.2f));
                case TIDE -> head.addOrReplaceChild(n, horn().addBox(-0.25f, -6, -2, 0.5f, 7, 6), PartPose.offsetAndRotation(s * 5.5f, -3, -1, -0.3f, s * 0.5f, 0));
                case VOID -> head.addOrReplaceChild(n, horn().addBox(-1, -9, -1, 2, 6, 2), PartPose.offsetAndRotation(s * 4, -6, 0, -0.2f, 0, s * 0.8f));
                case DRAGONSTEEL -> head.addOrReplaceChild(n, horn().addBox(-1, -1, 0, 2, 2, 10), PartPose.offsetAndRotation(s * 4.5f, -8, -2, 0.7f, s * 0.25f, 0));
            }
        }
        if (slot == EquipmentSlot.HEAD && (set == Armor.Set.ASHEN || set == Armor.Set.STORM || set == Armor.Set.VOID || set == Armor.Set.DRAGONSTEEL))
            head.addOrReplaceChild("crest", trim().addBox(-0.5f, -12, -4, 1, 3, 10), PartPose.ZERO);
        if (slot == EquipmentSlot.CHEST) {
            for (int s = -1; s <= 1; s += 2) {
                PartDefinition arm = root.getChild(s < 0 ? "right_arm" : "left_arm");
                float x = s < 0 ? -5 : 0;
                arm.addOrReplaceChild("pauldron", trim().addBox(x, -4.5f, -3.5f, 5, 3, 7), PartPose.offsetAndRotation(0, 0, 0, 0, 0, s * 0.15f));
                if (set != Armor.Set.MOSS) arm.addOrReplaceChild("spike", horn().addBox(-1, -3, -1, 2, 3, 2),
                        PartPose.offsetAndRotation(s * 4, -4, 0, 0, 0, s * 0.5f));
            }
            body.addOrReplaceChild("gem", trim().addBox(-1.5f, 2, -4, 3, 3, 1), PartPose.ZERO);
            if (set == Armor.Set.ASHEN || set == Armor.Set.STORM || set == Armor.Set.VOID || set == Armor.Set.DRAGONSTEEL)
                body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(36, 32).addBox(-5, 0, 0, 10, 18, 0.5f), PartPose.offsetAndRotation(0, 0, 3.5f, 0.15f, 0, 0));
            else for (int i = 0; i < 3; i++)
                body.addOrReplaceChild("spine" + i, horn().addBox(-0.5f, -1, 0, 1, 2, 3), PartPose.offsetAndRotation(0, 2 + i * 3, 3, -0.4f, 0, 0));
        }
        HumanoidModel<HumanoidRenderState> model = new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
        model.head.visible = keep.contains("head");
        model.hat.visible = false;
        model.body.visible = keep.contains("body");
        model.rightArm.visible = model.leftArm.visible = keep.contains("right_arm");
        model.rightLeg.visible = model.leftLeg.visible = keep.contains("right_leg");
        return model;
    }

    static void register() {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (Armor.Set set : Armor.Set.values()) for (int i = 0; i < 4; i++) {
            EquipmentSlot slot = slots[i];
            Item item = set.items.get(i);
            Identifier texture = Dragonfall.id("textures/armor/" + set.id + (slot == EquipmentSlot.LEGS ? "_legs" : "") + ".png");
            ArmorRenderer.register(context -> {
                HumanoidModel<HumanoidRenderState> model = build(set, slot);
                return (pose, collector, stack, state, s, light, context2) -> ArmorRenderer.submitTransformCopyingModel(
                        context2, state, model, state, true, collector, pose, RenderTypes.armorCutoutNoCull(texture),
                        light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, state.outlineColor);
            }, item);
        }
    }
}
