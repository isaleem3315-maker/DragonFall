package dev.dragonfall.client;

import dev.dragonfall.Species;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Code-built dragon. Texture rows: scales v=0, wing membrane v=64, horn/bone v=96. */
public class DragonModel extends EntityModel<DragonState> {
    private final ModelPart lids, tongue, earL, earR, body, neck, neck2, neck3, head, jaw;
    private final ModelPart[] tail = new ModelPart[5], wings = new ModelPart[2], mids = new ModelPart[2], tips = new ModelPart[2],
            thighs = new ModelPart[4], shins = new ModelPart[4], feet = new ModelPart[4];
    private final Species species;

    public DragonModel(ModelPart root, Species species) {
        super(root);
        this.species = species;
        body = root.getChild("body");
        neck = body.getChild("neck"); neck2 = neck.getChild("neck2"); neck3 = neck2.getChild("neck3");
        head = neck3.getChild("head"); jaw = head.getChild("jaw");
        lids = head.getChild("lids"); tongue = jaw.getChild("tongue"); earL = head.getChild("earL"); earR = head.getChild("earR");
        ModelPart t = body;
        for (int i = 0; i < 5; i++) tail[i] = t = t.getChild("tail" + i);
        for (int i = 0; i < 2; i++) {
            wings[i] = body.getChild(i == 0 ? "wingL" : "wingR"); mids[i] = wings[i].getChild("mid"); tips[i] = mids[i].getChild("tip");
        }
        for (int i = 0; i < 4; i++) { thighs[i] = body.getChild("leg" + i); shins[i] = thighs[i].getChild("shin"); feet[i] = shins[i].getChild("foot"); }
    }

    private static CubeListBuilder cubes(int v) { return CubeListBuilder.create().texOffs(0, v); }

    public static LayerDefinition create(Species s) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition body = mesh.getRoot().addOrReplaceChild("body",
                cubes(0).addBox(-7, -6, -11, 14, 12, 22).texOffs(0, 96).addBox(-5, 6, -10, 10, 1, 20), PartPose.offset(0, 11, 0));
        for (int i = 0; i < s.spines; i++) {
            float z = -9 + i * (18f / s.spines);
            float h = s == Species.FROST ? 3 + (i % 2) * 3 : s == Species.STORM ? 6 : 3;
            body.addOrReplaceChild("spine" + i, cubes(96).addBox(-0.5f, -h, 0, 1, h, 2),
                    PartPose.offsetAndRotation(0, -6, z, s == Species.MOSS ? 0 : -0.4f, 0, 0));
        }
        if (s == Species.MOSS) // mossy humps on the back
            body.addOrReplaceChild("humps", cubes(0).addBox(-6, -8, -7, 5, 3, 6).addBox(1, -9, 0, 5, 4, 7), PartPose.ZERO);

        PartDefinition neck = body.addOrReplaceChild("neck", cubes(0).addBox(-3.5f, -3.5f, -6, 7, 7, 8), PartPose.offset(0, -2, -10));
        PartDefinition neck2 = neck.addOrReplaceChild("neck2", cubes(0).addBox(-3, -3, -6, 6, 6, 8), PartPose.offset(0, 0, -5));
        PartDefinition neck3 = neck2.addOrReplaceChild("neck3", cubes(0).addBox(-2.6f, -2.6f, -6, 5.2f, 5.2f, 8), PartPose.offset(0, 0, -5));
        PartDefinition head = neck3.addOrReplaceChild("head",
                cubes(0).addBox(-4.5f, -4, -8, 9, 7, 8).texOffs(0, 0).addBox(-3, -2, -15, 6, 4, 7)
                        .texOffs(100, 112).addBox(-4.7f, -2, -7, 1, 2, 2).texOffs(100, 112).addBox(3.7f, -2, -7, 1, 2, 2),
                PartPose.offset(0, 0, -5));
        head.addOrReplaceChild("jaw", cubes(0).addBox(-3, 0, -11, 6, 2, 11).texOffs(0, 96).addBox(-2.5f, -1, -10.5f, 5, 1, 4), PartPose.offset(0, 2, -4));
        // eyelids sit just proud of the eyes; shown while blinking or asleep
        head.addOrReplaceChild("lids", cubes(0).addBox(-4.9f, -2.1f, -7.1f, 1, 2.2f, 2.2f).addBox(3.9f, -2.1f, -7.1f, 1, 2.2f, 2.2f), PartPose.ZERO);
        // brow ridges, nostrils and upper teeth
        head.addOrReplaceChild("face", cubes(0).addBox(-5, -3.5f, -8, 3, 1, 4).addBox(2, -3.5f, -8, 3, 1, 4)
                .addBox(-2.5f, -3, -15, 1.5f, 1, 2).addBox(1, -3, -15, 1.5f, 1, 2)
                .texOffs(0, 96).addBox(-2.9f, 2, -14.5f, 0.5f, 1, 1).addBox(2.4f, 2, -14.5f, 0.5f, 1, 1)
                .addBox(-2.9f, 2, -12, 0.5f, 1, 1).addBox(2.4f, 2, -12, 0.5f, 1, 1), PartPose.ZERO);
        head.getChild("jaw").addOrReplaceChild("tongue", cubes(64).addBox(-1, -0.5f, -8, 2, 0.5f, 8), PartPose.offset(0, 0, -1));
        for (int side = -1; side <= 1; side += 2)
            head.addOrReplaceChild(side < 0 ? "earR" : "earL", cubes(64).addBox(0, -3, 0, 0, 6, 6),
                    PartPose.offsetAndRotation(side * 4.5f, -0.5f, -1.5f, 0, side * 0.6f, 0));
        for (int i = 0; i < 2; i++) for (PartDefinition n : new PartDefinition[]{neck, neck2, neck3})
            n.addOrReplaceChild("ridge" + i, cubes(96).addBox(-0.5f, -2, 0, 1, 2, 1.5f), PartPose.offsetAndRotation(0, -3, -5 + i * 2.6f, -0.4f, 0, 0));
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < s.horns; i++) {
                float len = s == Species.STORM ? 14 : 8 - i;
                head.addOrReplaceChild("horn" + side + "_" + i, cubes(96).addBox(-1, -1, 0, 2, 2, len),
                        PartPose.offsetAndRotation(side * (3.5f - (i % 2)), -3 + i * 1.6f, -1,
                                s == Species.MOSS ? 0.9f - i * 0.4f : 0.45f - i * 0.2f, side * (0.2f + i * 0.2f), 0));
            }
        }

        PartDefinition link = body;
        for (int i = 0; i < 5; i++) {
            float r = 4 - i * 0.6f;
            link = link.addOrReplaceChild("tail" + i, cubes(0).addBox(-r, -r, 0, r * 2, r * 2, 9),
                    i == 0 ? PartPose.offset(0, -1, 10) : PartPose.offset(0, 0, 8));
            if (s.spines > 2) link.addOrReplaceChild("fin", cubes(96).addBox(-0.5f, -r - 2, 2, 1, 2, 3), PartPose.ZERO);
        }
        CubeListBuilder end = switch (s) {
            case EMBER -> cubes(96).addBox(-6, -0.5f, 6, 12, 1, 7);
            case FROST -> cubes(96).addBox(-1.5f, -6, 7, 3, 12, 3).addBox(-5, -1, 8, 10, 2, 2);
            case STORM -> cubes(64).addBox(-9, 0, 4, 18, 0, 12);
            case MOSS -> cubes(96).addBox(-4, -4, 8, 8, 8, 7);
            case SAND -> cubes(96).addBox(-2, -2, 8, 4, 4, 5).addBox(-0.5f, -6, 11, 1, 5, 2);
            case TIDE -> cubes(64).addBox(0, -8, 4, 0, 16, 12);
            case VOID -> cubes(96).addBox(-7, -0.5f, 8, 3, 1, 8).addBox(4, -0.5f, 8, 3, 1, 8).addBox(-0.5f, -0.5f, 8, 1, 1, 11);
        };
        link.addOrReplaceChild("end", end, PartPose.ZERO);

        for (int side = -1; side <= 1; side += 2) {
            float a = s.wing * 0.7f, c = s.wing * 0.65f, d = s.wing * 0.65f;
            PartDefinition wing = body.addOrReplaceChild(side < 0 ? "wingR" : "wingL",
                    cubes(96).addBox(side < 0 ? -a : 0, -1.5f, -1.5f, a, 3, 3).texOffs(0, 64).addBox(side < 0 ? -a : 0, 0, 1, a, 0, 19),
                    PartPose.offset(side * 7, -5, -6));
            PartDefinition mid = wing.addOrReplaceChild("mid",
                    cubes(96).addBox(side < 0 ? -c : 0, -1.2f, -1.2f, c, 2.4f, 2.4f).texOffs(0, 64).addBox(side < 0 ? -c : 0, 0, 1, c, 0, 18),
                    PartPose.offset(side * a, 0, 0));
            PartDefinition tip = mid.addOrReplaceChild("tip",
                    cubes(96).addBox(side < 0 ? -d : 0, -0.7f, -0.7f, d, 1.4f, 1.4f).texOffs(0, 64).addBox(side < 0 ? -d : 0, 0, 0.5f, d, 0, 13),
                    PartPose.offset(side * c, 0, 0));
            for (int i = 0; i < 3; i++) // finger bones fanning through the membrane
                mid.addOrReplaceChild("finger" + i, cubes(96).addBox(-0.5f, -0.5f, 0, 1, 1, 18 - i * 2),
                        PartPose.offsetAndRotation(side * c * (i * 0.33f + 0.1f), 0, 0, 0, side * (0.6f - i * 0.25f), 0));
            mid.addOrReplaceChild("claw", cubes(96).addBox(-0.5f, -3, -0.5f, 1, 3, 1), PartPose.offsetAndRotation(side * c, 0, 0, 0.5f, 0, side * 0.3f));
        }

        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? 6 : -6, z = i < 2 ? -7 : 7;
            PartDefinition leg = body.addOrReplaceChild("leg" + i, cubes(0).addBox(-2.5f, -1, -3, 5, 8, 6), PartPose.offset(x, 0, z));
            PartDefinition shin = leg.addOrReplaceChild("shin", cubes(0).addBox(-2, -0.5f, -2, 4, 6, 4), PartPose.offset(0, 6, 0));
            shin.addOrReplaceChild("foot", cubes(0).addBox(-2.5f, 0, -3, 5, 2, 5)
                    .texOffs(0, 96).addBox(-2.5f, 1, -5, 1, 1, 2).addBox(-0.5f, 1, -5, 1, 1, 2).addBox(1.5f, 1, -5, 1, 1, 2), PartPose.offset(0, 5, -1));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override public void setupAnim(DragonState s) {
        super.setupAnim(s);
        float t = s.ageInTicks, fly = ease(s.fly), sleep = ease(s.sleep), perch = ease(s.perch), open = ease(s.open);
        float ground = 1 - fly, glide = s.glide * fly, death = ease(s.death), alive = 1 - death, bite = s.attack;
        float breathe = Mth.sin(t * (sleep > 0.5f ? 0.05f : 0.09f)) * alive;
        // wingbeat: warped so the downstroke is quicker and stronger than the recovery
        float p = s.phase + 0.45f * Mth.sin(s.phase);
        float beat = 1 - glide * 0.9f;
        // bite: pull back (wind up), lunge, recover
        float wind = bump(bite, 0, 0.45f), lunge = bump(bite, 0.3f, 1f);

        // walk: a lateral-sequence gait with weight shifting
        float swing = s.walkAnimationPos * 0.5f, amp = Math.min(s.walkAnimationSpeed, 1) * ground * (1 - sleep) * alive;

        body.y += breathe * 0.4f + sleep * 6 + death * 7 + Mth.sin(p - 1.6f) * 2.2f * fly * beat + Math.abs(Mth.sin(swing)) * amp;
        body.z += wind * 2 - lunge * 4;
        body.xScale = 1 + breathe * 0.025f;
        body.xRot = -perch * 0.45f + s.pitch * fly - open * 0.12f * ground + Mth.sin(p) * 0.05f * fly * beat - wind * 0.12f + lunge * 0.1f;
        body.zRot = s.bank * fly + Mth.sin(swing) * 0.05f * amp + death * 0.25f;
        body.yRot = Mth.sin(swing) * 0.05f * amp;

        float[] step = {0, Mth.PI, Mth.PI * 1.5f, Mth.PI * 0.5f};
        for (int i = 0; i < 4; i++) {
            boolean front = i < 2;
            float ph = swing + step[i];
            float lift = Math.max(0, Mth.sin(ph)) * amp;
            float x = Mth.cos(ph) * 0.65f * amp
                    + fly * (front ? 1.0f + Mth.sin(p - 2.5f) * 0.12f : 1.3f + Mth.sin(p - 3f) * 0.15f)
                    + sleep * (front ? -1.4f : -1.1f) + perch * (front ? 0.45f : -0.6f) - death * (front ? 0.9f : -0.9f);
            float knee = lift * 0.9f + fly * (front ? -0.8f : 0.5f) + sleep * (front ? -0.1f : 2.3f);
            thighs[i].xRot = x - lift * 0.25f + (front ? -lunge * 0.3f : 0);
            shins[i].xRot = knee;
            feet[i].xRot = -(x + knee) * ground * (1 - sleep) * alive + fly * 0.6f + sleep * (front ? 1.5f : -1.2f); // feet stay flat on the ground
            thighs[i].y -= lift * 1.5f + sleep * 2.5f;
            thighs[i].zRot = death * (i % 2 == 0 ? -0.7f : 0.7f);
        }

        // neck and head: an S-curve on the ground, straight and streamlined in flight
        float yaw = s.yRot * Mth.DEG_TO_RAD * (1 - sleep) * alive, look = s.xRot * Mth.DEG_TO_RAD * (1 - sleep) * alive;
        float n = species.neckPitch * ground * (1 - lunge);
        float bob = Mth.sin(swing * 2) * 0.05f * amp + Mth.sin(p - 0.8f) * 0.08f * fly * beat;
        neck.xRot = n - open * 0.3f + sleep * 0.7f + death * 0.5f + breathe * 0.03f + bob - wind * 0.45f + lunge * 0.2f - s.pitch * fly * 0.3f;
        neck2.xRot = n * 0.4f + sleep * 0.25f + death * 0.3f - bob * 0.5f - wind * 0.25f + lunge * 0.15f;
        neck3.xRot = -n * 0.35f + sleep * 0.1f + death * 0.2f - bob * 0.5f + wind * 0.15f;
        head.xRot = -n * 1.0f + look - open * 0.2f - sleep * 0.6f - death * 0.4f + wind * 0.3f + lunge * 0.15f - s.pitch * fly * 0.4f;
        neck.yRot = yaw * 0.25f + sleep * 0.8f; neck2.yRot = yaw * 0.25f + sleep * 0.75f; neck3.yRot = yaw * 0.2f + sleep * 0.6f;
        head.yRot = yaw * 0.3f + sleep * 0.4f;
        head.zRot = death * 0.5f - s.bank * fly * 0.6f; // eyes stay level through a banked turn
        float roarShake = open * Mth.sin(t * 2.4f) * 0.05f;
        head.yRot += roarShake;
        jaw.xRot = open * (0.75f + Mth.sin(t * 2) * 0.05f) + wind * 0.9f + bump(bite, 0.4f, 0.6f) * 0.3f
                + Math.max(0, breathe) * 0.06f + death * 0.35f;

        // tail: a travelling wave that also lags behind turns and pitch changes
        for (int i = 0; i < 5; i++) {
            float lag = i * 0.75f, weight = 0.4f + i * 0.15f;
            tail[i].yRot = Mth.sin(t * 0.07f + s.seed - lag) * 0.16f * weight * (1 - sleep) * alive + Mth.sin(swing - lag) * 0.18f * amp
                    - s.bank * fly * 0.22f * weight - sleep * (0.45f + i * 0.08f) + lunge * Mth.sin(i * 0.9f) * 0.15f;
            tail[i].xRot = (i == 0 ? -0.3f : i < 3 ? 0.05f : 0.14f) * ground * (1 - sleep) + Mth.sin(p - 1.2f - lag) * 0.11f * fly * beat
                    - s.pitch * fly * 0.14f + open * 0.06f * i * ground + (i == 0 ? perch * 0.3f - death * 0.2f : death * 0.05f);
        }

        // wings: folded on the ground, mantling on a roar, three joints that whip through each beat
        float spread = Math.max(Math.max(fly, open * 0.8f * ground), death * 0.85f);
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1 : -1; wings[i].zScale = Mth.lerp(spread, 0.55f, 1);
            float flapA = Mth.sin(p) * 0.75f * beat - glide * 0.12f + Mth.sin(t * 0.3f) * 0.03f * glide;
            float flapB = Mth.sin(p - 0.9f) * 0.55f * beat + glide * 0.05f;
            float flapC = Mth.sin(p - 1.8f) * 0.6f * beat + glide * 0.18f;
            float mantle = -open * ground * (0.65f + Mth.sin(t * 0.9f) * 0.06f);
            float zFly = Mth.lerp(death, flapA + mantle + s.bank * side * 0.12f, 0.42f);
            wings[i].zRot = side * Mth.lerp(spread, -0.45f - breathe * 0.04f, zFly);
            wings[i].yRot = -side * Mth.lerp(spread, 1.45f, 0.1f + Math.max(0, Mth.cos(p)) * 0.12f * fly * beat);
            wings[i].xRot = Mth.lerp(spread, -0.7f, fly * (Mth.cos(p) * 0.22f * beat));
            mids[i].zRot = side * Mth.lerp(spread, -0.25f, flapB * fly);
            mids[i].yRot = -side * Mth.lerp(spread, -2.6f, Math.max(0, Mth.cos(p - 0.6f)) * 0.35f * fly * beat);
            tips[i].zRot = side * Mth.lerp(spread, 0, flapC * fly);
            tips[i].yRot = -side * Mth.lerp(spread, 2.7f, Math.max(0, Mth.cos(p - 1.2f)) * 0.55f * fly * beat + glide * 0.12f);
        }

        // idle life, offset per dragon so a group never moves in unison
        float clock = t + s.seed * 137;
        float calm = ground * (1 - sleep) * (1 - open) * alive * (1 - Math.min(s.walkAnimationSpeed * 3, 1));
        float yawn = pulse(clock, 700, 50) * calm, stretch = pulse(clock + 300, 900, 60) * calm, sniff = pulse(clock + 150, 260, 30) * calm;
        float scratch = pulse(clock + 620, 1100, 50) * calm;
        jaw.xRot += yawn * 0.9f;
        neck.xRot -= yawn * 0.3f - sniff * 0.6f;
        head.xRot -= yawn * 0.4f - sniff * (0.2f + Mth.sin(t * 1.5f) * 0.08f);
        head.zRot += pulse(clock + 500, 480, 70) * calm * 0.3f; // curious tilt
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? 1 : -1;
            wings[i].zRot -= side * stretch * 0.8f; wings[i].yRot += side * stretch * 0.9f;
            mids[i].yRot -= side * stretch * 1.8f; tips[i].yRot += side * stretch * 1.8f;
        }
        body.xRot += stretch * 0.15f;
        thighs[2].xRot -= scratch * 1.3f; shins[2].xRot += scratch * (1.2f + Mth.sin(t * 1.9f) * 0.4f);
        neck.yRot -= scratch * 0.4f; head.zRot += scratch * 0.35f;

        lids.visible = sleep > 0.5f || yawn > 0.6f || death > 0.4f || clock % 90 < 4;
        tongue.z = -1 - open * (2 + Mth.sin(t * 2.5f));
        float twitch = pulse(clock, 130, 10) * 0.5f;
        earL.yRot = 0.6f + twitch + open * 0.4f - glide * 0.3f; earR.yRot = -0.6f - twitch - open * 0.4f + glide * 0.3f;
        float throat = 1 + open * (0.15f + Mth.sin(t * 1.8f) * 0.05f);
        neck2.xScale = throat; neck2.yScale = throat;
        head.xScale = head.yScale = head.zScale = s.scale < 0.95f ? 1 + (1 - s.scale) * 0.45f : 1; // big-headed hatchlings
    }

    private static float ease(float x) { return x * x * (3 - 2 * x); }

    /** A half sine over [from, to], zero outside it. */
    private static float bump(float x, float from, float to) {
        return x > from && x < to ? Mth.sin((x - from) / (to - from) * Mth.PI) : 0;
    }

    /** A smooth 0 to 1 to 0 bump lasting length ticks, once every period ticks. */
    private static float pulse(float clock, int period, int length) {
        float p = clock % period;
        return p < length ? Mth.sin(p / length * Mth.PI) : 0;
    }
}
