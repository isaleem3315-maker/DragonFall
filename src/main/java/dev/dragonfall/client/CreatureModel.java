package dev.dragonfall.client;

import dev.dragonfall.Creature.Kind;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Jointed creatures. Texture: fur v=0, head v=24, legs u=44, accent rows v=40 and below. */
public class CreatureModel extends EntityModel<CreatureState> {
    private final Kind kind;

    public CreatureModel(Kind kind) { super(create(kind).bakeRoot()); this.kind = kind; }

    private static CubeListBuilder at(int u, int v) { return CubeListBuilder.create().texOffs(u, v); }

    private static int legLength(Kind k) { return k == Kind.TIDE_TURTLE ? 6 : k == Kind.MOSS_OX ? 8 : k == Kind.SNOW_DEER ? 12 : 9; }

    private static LayerDefinition create(Kind k) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        if (k == Kind.GLOW_MOTH) {
            PartDefinition body = root.addOrReplaceChild("body", at(0, 0).addBox(-2, -2, -3, 4, 4, 5), PartPose.offset(0, 18, 0));
            body.addOrReplaceChild("abdomen", at(0, 0).addBox(-1.5f, -1.5f, 0, 3, 3, 5).texOffs(0, 40).addBox(-1.7f, -1.7f, 1.5f, 3.4f, 3.4f, 1), PartPose.offset(0, 0, 2));
            PartDefinition head = body.addOrReplaceChild("head", at(0, 24).addBox(-2, -2, -3, 4, 4, 3), PartPose.offset(0, 0, -3));
            for (int s = -1; s <= 1; s += 2) {
                head.addOrReplaceChild("ear" + s, at(0, 40).addBox(-0.5f, -5, -0.5f, 1, 5, 1).addBox(-1, -6, -1, 2, 2, 2),
                        PartPose.offsetAndRotation(s, -2, -2, 0.5f, 0, s * 0.4f));
                body.addOrReplaceChild("wing" + s, at(0, 48).addBox(s < 0 ? -10 : 0, 0, -4, 10, 0, 7), PartPose.offset(s * 2, -1, -1));
                body.addOrReplaceChild("hind" + s, at(0, 48).addBox(s < 0 ? -7 : 0, 0, -1, 7, 0, 6), PartPose.offset(s * 2, -0.5f, 1));
                for (int i = 0; i < 3; i++) body.addOrReplaceChild("foot" + s + i, at(0, 40).addBox(-0.25f, 0, -0.25f, 0.5f, 3, 0.5f),
                        PartPose.offsetAndRotation(s * 1.5f, 2, -2 + i * 1.8f, 0, 0, -s * 0.4f));
            }
            return LayerDefinition.create(mesh, 64, 64);
        }
        int legs = legLength(k), upper = legs / 2 + 1;
        int w = k == Kind.MOSS_OX || k == Kind.TIDE_TURTLE ? 14 : k == Kind.ASH_BOAR ? 11 : 8, len = k == Kind.MOSS_OX || k == Kind.TIDE_TURTLE ? 18 : 14;
        PartDefinition body = root.addOrReplaceChild("body", at(0, 0).addBox(-w / 2f, -4, -len / 2f, w, 8, len), PartPose.offset(0, 20 - legs, 0));
        PartDefinition head = body.addOrReplaceChild("head", at(0, 24).addBox(-3, -5, -6, 6, 6, 7).addBox(-2, -2, -9, 4, 2, 3)
                .texOffs(0, 40).addBox(-1, -2.4f, -9.4f, 2, 1, 1), PartPose.offset(0, -2, -len / 2f));
        head.addOrReplaceChild("jaw", at(0, 24).addBox(-1.8f, 0, -3, 3.6f, 1, 3), PartPose.offset(0, 0, -6));
        head.addOrReplaceChild("lids", at(0, 24).addBox(-2.6f, -3.6f, -6.1f, 1.4f, 1.6f, 0.2f).addBox(1.2f, -3.6f, -6.1f, 1.4f, 1.6f, 0.2f), PartPose.ZERO);
        for (int s = -1; s <= 1; s += 2) {
            head.addOrReplaceChild("ear" + s, at(44, 16).addBox(-1, -3, -0.5f, 2, 3, 1),
                    PartPose.offsetAndRotation(s * 2.5f, -4.5f, -1, 0, 0, s * 0.5f));
            String n = "deco" + s;
            switch (k) {
                case SNOW_DEER -> head.addOrReplaceChild(n, at(0, 40).addBox(-0.5f, -10, 0, 1, 10, 1).addBox(-0.5f, -7, -4, 1, 1, 4)
                        .addBox(-0.5f, -10, 1, 1, 1, 4).addBox(-0.5f, -13, 4, 1, 4, 1), PartPose.offsetAndRotation(s * 1.5f, -5, -2, -0.2f, 0, s * 0.45f));
                case MOUNTAIN_RAM -> head.addOrReplaceChild(n, at(0, 40).addBox(-1.5f, -2, -2, 3, 3, 7).addBox(-1.5f, 1, 2, 3, 5, 3).addBox(-1.5f, 3, -2, 3, 3, 4),
                        PartPose.offsetAndRotation(s * 4, -4, -1, 0, s * 0.2f, 0));
                case MOSS_OX -> head.addOrReplaceChild(n, at(0, 40).addBox(s < 0 ? -5 : 0, -1, -1, 5, 2, 2).addBox(s < 0 ? -5 : 3, -4, -1, 2, 3, 2), PartPose.offset(s * 3, -4, -2));
                case ASH_BOAR -> head.addOrReplaceChild(n, at(0, 40).addBox(-0.5f, -3, -1, 1, 4, 1).addBox(-0.5f, -3, -2, 1, 1, 1), PartPose.offsetAndRotation(s * 2.3f, 0, -8, 0.3f, 0, s * 0.35f));
                case VOID_STALKER -> head.addOrReplaceChild(n, at(0, 40).addBox(-0.5f, -0.5f, 0, 1, 1, 8), PartPose.offsetAndRotation(s * 2.5f, -4, -3, 0.5f, s * 0.4f, 0));
                case SAND_JACKAL, CRYSTAL_FOX -> head.addOrReplaceChild(n, at(44, 16).addBox(-1.2f, -5, -0.5f, 2.4f, 5, 1), PartPose.offsetAndRotation(s * 2, -4.8f, -2, 0, 0, s * 0.25f));
                case TIDE_TURTLE -> head.addOrReplaceChild(n, at(0, 40).addBox(-0.5f, -1, 0, 1, 2, 3), PartPose.offsetAndRotation(s * 3, -2, -2, 0, s * 0.6f, 0));
                default -> head.addOrReplaceChild(n, at(0, 40).addBox(-0.5f, -1.5f, -1, 1, 2, 1), PartPose.offset(s * 1.3f, 1, -8)); // fangs
            }
        }
        if (k == Kind.FIRE_WOLF) for (int i = 0; i < 5; i++) // burning mane
            body.addOrReplaceChild("mane" + i, at(0, 40).addBox(-1, -3, -1, 2, 3, 2), PartPose.offsetAndRotation((i % 2) * 2 - 1, -4, -len / 2f + i * 2, -0.6f, 0, 0));
        if (k == Kind.MOSS_OX) {
            body.addOrReplaceChild("moss", at(0, 40).addBox(-5, -6, -6, 10, 2, 12), PartPose.ZERO);
            for (int i = 0; i < 4; i++)
                body.addOrReplaceChild("sprout" + i, at(0, 40).addBox(-0.5f, -4, -0.5f, 1, 4, 1).addBox(-1.5f, -5, -1.5f, 3, 1, 3),
                        PartPose.offset(i % 2 == 0 ? -3 : 3, -6, -4 + i * 2.6f));
        }
        if (k == Kind.MOUNTAIN_RAM) body.addOrReplaceChild("wool", at(0, 0).addBox(-5, -5.5f, -6, 10, 6, 11), PartPose.ZERO);
        if (k == Kind.TIDE_TURTLE) body.addOrReplaceChild("shell", at(0, 40).addBox(-8, -8, -9, 16, 5, 18).addBox(-6, -10, -7, 12, 2, 14), PartPose.ZERO);
        if (k == Kind.ASH_BOAR) for (int i = 0; i < 5; i++)
            body.addOrReplaceChild("bristle" + i, at(0, 40).addBox(-0.5f, -3, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(0, -4, -5 + i * 2.4f, -0.5f, 0, 0));
        if (k == Kind.VOID_STALKER) for (int i = 0; i < 4; i++)
            body.addOrReplaceChild("shard" + i, at(0, 40).addBox(-0.5f, -5, -0.5f, 1, 5, 1), PartPose.offsetAndRotation((i % 2) * 4 - 2, -4, -4 + i * 2.8f, -0.6f, 0, (i % 2 == 0 ? -0.4f : 0.4f)));
        if (k == Kind.CRYSTAL_FOX) for (int i = 0; i < 3; i++)
            body.addOrReplaceChild("crystal" + i, at(0, 40).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(i - 1, -3.5f, -2 + i * 3, -0.3f, 0.7f, (i - 1) * 0.4f));
        body.addOrReplaceChild("tail", at(44, 24).addBox(-1.5f, -1.5f, 0, 3, 3, k == Kind.FIRE_WOLF || k == Kind.SAND_JACKAL || k == Kind.CRYSTAL_FOX || k == Kind.VOID_STALKER ? 9 : 4), PartPose.offset(0, -2, len / 2f));
        for (int i = 0; i < 4; i++) { // upper leg, knee, lower leg with hoof or paw
            PartDefinition leg = body.addOrReplaceChild("leg" + i, at(44, 0).addBox(-1.5f, -1, -1.5f, 3, upper + 1, 3),
                    PartPose.offset((i % 2 == 0 ? 1 : -1) * (w / 2f - 1.5f), 4, (i < 2 ? -1 : 1) * (len / 2f - 2)));
            leg.addOrReplaceChild("shin", at(44, 0).addBox(-1.2f, 0, -1.2f, 2.4f, legs - upper, 2.4f)
                    .texOffs(0, 40).addBox(-1.5f, legs - upper - 1.5f, -2, 3, 1.5f, 3.5f), PartPose.offset(0, upper, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override public void setupAnim(CreatureState s) {
        super.setupAnim(s);
        ModelPart body = root.getChild("body"), head = body.getChild("head");
        float t = s.ageInTicks, clock = t + s.seed * 91;
        head.yRot = s.yRot * Mth.DEG_TO_RAD;
        head.xRot = s.xRot * Mth.DEG_TO_RAD;
        if (kind == Kind.GLOW_MOTH) {
            for (int side = -1; side <= 1; side += 2) {
                body.getChild("wing" + side).zRot = side * Mth.sin(t * 1.4f) * 0.9f;
                body.getChild("hind" + side).zRot = side * Mth.sin(t * 1.4f - 0.8f) * 0.7f;
                head.getChild("ear" + side).xRot += Mth.sin(t * 0.2f + side) * 0.2f;
            }
            body.getChild("abdomen").xRot = -0.25f + Mth.sin(t * 0.25f) * 0.15f;
            body.y += Mth.sin(t * 0.2f) * 2;
            return;
        }
        float walk = s.walkAnimationPos * 0.66f, amount = Math.min(s.walkAnimationSpeed, 1);
        float breathe = Mth.sin(t * 0.1f);
        body.xScale = 1 + breathe * 0.02f;
        body.y += Math.abs(Mth.sin(walk)) * amount;
        body.zRot = Mth.sin(walk) * 0.05f * amount;
        float run = Mth.clamp((amount - 0.6f) * 2.5f, 0, 1); // trot blends into a bounding gallop
        body.xRot = Mth.sin(walk * 2) * 0.08f * run;
        // strike: crouch, spring, recover
        float wind = s.attack < 0.4f ? Mth.sin(s.attack / 0.4f * Mth.PI) : 0;
        float lunge = s.attack > 0.3f && s.attack < 1 ? Mth.sin((s.attack - 0.3f) / 0.7f * Mth.PI) : 0;
        body.z += wind * 2 - lunge * 4;
        body.xRot += wind * 0.18f - lunge * 0.22f;
        head.xRot = Mth.lerp(s.graze, head.xRot, 1.1f + Mth.sin(t * 0.8f) * 0.1f) - wind * 0.4f + lunge * 0.55f;
        head.yRot *= 1 - s.graze;
        head.y += s.graze * 3;
        head.z -= lunge * 2;
        head.getChild("jaw").xRot = s.attack * 0.8f + s.graze * Math.abs(Mth.sin(t * 0.9f)) * 0.3f
                + (kind == Kind.FIRE_WOLF ? Math.max(0, breathe) * 0.2f : 0); // wolves pant
        head.getChild("lids").visible = clock % 80 < 4;
        float twitch = clock % 110 < 8 ? Mth.sin(clock * 1.2f) * 0.4f : 0;
        head.getChild("ear-1").zRot -= twitch;
        head.getChild("ear1").zRot += twitch * 0.5f;

        ModelPart tail = body.getChild("tail");
        tail.yRot = Mth.sin(t * (kind == Kind.FIRE_WOLF ? 0.3f : 0.1f)) * 0.4f;
        tail.xRot = -0.4f + twitch * 0.6f;
        for (int i = 0; i < 4; i++) {
            ModelPart leg = body.getChild("leg" + i), shin = leg.getChild("shin");
            float trot = i == 1 || i == 2 ? Mth.PI : 0, gallop = i < 2 ? (i % 2) * 0.5f : Mth.PI + (i % 2) * 0.5f;
            float phase = walk + Mth.lerp(run, trot, gallop);
            leg.xRot = Mth.cos(phase) * amount + (i < 2 ? -lunge * 0.8f : wind * 0.3f);
            shin.xRot = Math.max(0, Mth.sin(phase)) * amount * 1.1f; // knee lifts on the forward swing
        }
        if (s.sitting) {
            body.xRot = -0.5f;
            body.y += 3;
            head.xRot += 0.5f;
            for (int i = 0; i < 4; i++) {
                ModelPart leg = body.getChild("leg" + i);
                leg.xRot = i < 2 ? 0.5f : -1.2f;
                leg.getChild("shin").xRot = i < 2 ? 0 : 1.6f;
            }
            tail.xRot = 0.2f;
        }
        if (kind == Kind.VOID_STALKER) for (int i = 0; i < 4; i++) body.getChild("shard" + i).y += Mth.sin(t * 0.15f + i * 1.7f) * 0.8f - 0.8f;
        if (kind == Kind.ASH_BOAR) for (int i = 0; i < 5; i++) body.getChild("bristle" + i).yScale = 1 + wind + lunge * 0.6f + Mth.sin(t * 0.6f + i) * 0.1f;
        if (kind == Kind.CRYSTAL_FOX) for (int i = 0; i < 3; i++) body.getChild("crystal" + i).yScale = 1 + Mth.sin(t * 0.12f + i * 2) * 0.12f;
        if (kind == Kind.FIRE_WOLF) for (int i = 0; i < 5; i++) body.getChild("mane" + i).yScale = 1 + Mth.sin(t * 0.9f + i * 2) * 0.35f;
        if (kind == Kind.MOSS_OX) for (int i = 0; i < 4; i++) body.getChild("sprout" + i).zRot = Mth.sin(t * 0.08f + i) * 0.15f + Mth.sin(walk) * amount * 0.2f;
    }
}
