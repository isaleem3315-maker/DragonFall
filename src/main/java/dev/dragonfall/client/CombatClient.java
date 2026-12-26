package dev.dragonfall.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dragonfall.Combat;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import dev.dragonfall.Dragonfall;
import dev.dragonfall.Species;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.sdl.SDLScancode;

/** Parry (V) and dash (Left Alt). The dash moves on the client so it feels instant. */
final class CombatClient {
    private static int parryWait, dashWait, dashTrail, parryArc;

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addFx(LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper, AvatarRenderer<?> avatar) {
        helper.register(new PlayerFxLayer((RenderLayerParent) avatar));
    }

    static void register() {
        KeyMapping parry = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dragonfall.parry",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_V, KeyMapping.Category.MISC));
        KeyMapping dash = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dragonfall.dash",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_LALT, KeyMapping.Category.MISC));
        ClientPlayNetworking.registerGlobalReceiver(Combat.Success.TYPE, (payload, context) -> {
            var p = context.player();
            Dragonfall.shake.accept(7f); // white flash and jolt
            PlayerPose.parryAt = p.tickCount - 2;
            PlayerPose.freeze = true; // hold the impact frame
            parryWait = 0;
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) addFx(helper, avatar);
        });
        HudElementRegistry.addLast(Dragonfall.id("wind"), (graphics, delta) -> { // first person speed lines
            var p = Minecraft.getInstance().player;
            if (p == null) return;
            int age = p.tickCount - PlayerPose.dashAt;
            if (age < 0 || age >= 9) return;
            int w = graphics.guiWidth(), h = graphics.guiHeight(), colour = (int) (170 * (1 - age / 9f)) << 24 | 0xFFFFFF;
            for (int i = 0; i < 26; i++) {
                int y = (i * 97 + age * 13) % h, len = w / 12 + (i * 41) % (w / 7 + 1), x = (i * 29 + age * 9) % (w / 10 + 1);
                if (i % 2 == 0) graphics.fill(x, y, x + len, y + 1, colour);
                else graphics.fill(w - x - len, y, w - x, y + 1, colour);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (parryWait > 0) parryWait--;
            if (dashWait > 0) dashWait--;
            if (mc.player != null && mc.level != null) {
                var p = mc.player;
                if (dashTrail > 0) { // afterimage streak
                    dashTrail--;
                    Vec3 v = p.getDeltaMovement();
                    for (int i = 0; i < 6; i++) // wind puffs thrown backwards
                        mc.level.addParticle(ParticleTypes.CLOUD, p.getRandomX(0.9), p.getY() + p.getRandom().nextDouble() * 1.4, p.getRandomZ(0.9), -v.x * 0.35, 0.01, -v.z * 0.35);
                }
                if (parryArc > 0) { // blade arc sweeping across the front
                    parryArc--;
                    double base = Math.toRadians(p.getYRot()) + (parryArc - 1.5) * 0.55;
                    for (int i = 0; i < 6; i++) {
                        double a = base + i * 0.09;
                        mc.level.addParticle(Dragonfall.glow(Species.SAND), p.getX() - Math.sin(a) * 1.5, p.getEyeY() - 0.45 + i * 0.03, p.getZ() + Math.cos(a) * 1.5, 0, 0, 0);
                    }
                }
            }
            while (parry.consumeClick()) if (mc.player != null && parryWait == 0) {
                parryWait = Combat.PARRY_COOLDOWN;
                parryArc = 4;
                PlayerPose.parryAt = mc.player.tickCount;
                PlayerPose.freeze = false;
                PlayerPose.side = -PlayerPose.side; // alternate left and right
                mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
                ClientPlayNetworking.send(Combat.Parry.INSTANCE);
            }
            while (dash.consumeClick()) if (mc.player != null && dashWait == 0 && mc.player.getVehicle() == null) {
                dashWait = Combat.DASH_COOLDOWN;
                dashTrail = 6;
                PlayerPose.dashAt = mc.player.tickCount;
                Dragonfall.shake.accept(1.5f);
                int ahead = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
                int left = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
                if (ahead == 0 && left == 0) ahead = -1; // standing still: hop back
                double yaw = Math.toRadians(mc.player.getYRot());
                float len = Mth.sqrt(ahead * ahead + left * left);
                PlayerPose.tailX = -left / len;
                PlayerPose.tailZ = ahead / len;
                Vec3 d = new Vec3(-Math.sin(yaw) * ahead + Math.cos(yaw) * left, 0, Math.cos(yaw) * ahead + Math.sin(yaw) * left)
                        .normalize().scale(1.1);
                mc.player.setDeltaMovement(d.x, 0.2, d.z);
                ClientPlayNetworking.send(Combat.Dash.INSTANCE);
            }
        });
    }
}
