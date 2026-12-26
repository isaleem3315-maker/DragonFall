package dev.dragonfall.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dragonfall.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.sdl.SDLScancode;

/** Boss health and posture bars, the mount attack list and its six keys. */
final class BossHud {
    static void register() {
        int[] codes = {SDLScancode.SDL_SCANCODE_Z, SDLScancode.SDL_SCANCODE_X, SDLScancode.SDL_SCANCODE_C,
                SDLScancode.SDL_SCANCODE_B, SDLScancode.SDL_SCANCODE_N, SDLScancode.SDL_SCANCODE_H};
        KeyMapping[] keys = new KeyMapping[codes.length];
        for (int i = 0; i < codes.length; i++)
            keys[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dragonfall.attack" + (i + 1),
                    InputConstants.Type.KEYBOARD, codes[i], KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (int i = 0; i < keys.length; i++)
                while (keys[i].consumeClick())
                    if (mc.player != null && mc.player.getVehicle() instanceof DragonEntity) ClientPlayNetworking.send(new Combat.Attack(i));
        });
        HudElementRegistry.addLast(Dragonfall.id("boss"), (graphics, delta) -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            if (mc.player.getVehicle() instanceof DragonEntity mount) {
                var moves = Moves.of(mount.species);
                for (int i = 0; i < moves.length; i++)
                    graphics.text(mc.font, "[" + keys[i].getTranslatedKeyMessage().getString() + "] " + moves[i].name(), 6, 40 + i * 11, 0xFFFFFFFF, true);
            }
            LivingEntity boss = null;
            double best = 40 * 40;
            for (var e : mc.level.entitiesForRendering()) {
                boolean is = e instanceof KnightEntity || e instanceof DragonEntity d && d.stage() >= 3 && !d.isTamed() && !d.isCorpse();
                if (is && ((LivingEntity) e).isAlive() && e.distanceToSqr(mc.player) < best) { best = e.distanceToSqr(mc.player); boss = (LivingEntity) e; }
            }
            if (!(boss instanceof Boss b)) return;
            int w = 182, x = graphics.guiWidth() / 2 - w / 2, y = 20;
            int glow = b.glow(), edge = glow == 1 ? 0xFF30FF50 : glow == 2 ? 0xFFFF2020 : 0xFF8A6A2A;
            String name = boss.getDisplayName().getString() + (glow == 1 ? "  - PARRY" : glow == 2 ? "  - DODGE" : "");
            graphics.text(mc.font, name, graphics.guiWidth() / 2 - mc.font.width(name) / 2, y - 11, glow == 0 ? 0xFFFFFFFF : edge, true);
            graphics.fill(x - 2, y - 2, x + w + 2, y + 14, edge);
            graphics.fill(x - 1, y - 1, x + w + 1, y + 13, 0xFF101014);
            int hp = (int) (w * boss.getHealth() / boss.getMaxHealth());
            graphics.fill(x, y, x + hp, y + 7, 0xFFB01822);
            graphics.fill(x, y, x + hp, y + 2, 0xFFE8505A);
            int half = (int) (w / 2 * b.posture());
            graphics.fill(x + w / 2 - half, y + 9, x + w / 2 + half, y + 12, b.posture() > 0.75f ? 0xFFFFF0A0 : 0xFFE89A20);
            for (int i = 1; i < 4; i++) graphics.fill(x + w * i / 4, y, x + w * i / 4 + 1, y + 7, 0x80000000);
        });
    }
}
