package dev.dragonfall.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dragonfall.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import org.lwjgl.sdl.SDLScancode;

/** Screen shake, hit flash, set-ability key and its cooldown bar. No shaders. */
final class ClientFx {
    private static float shake, flash, applied;

    static void register() {
        Dragonfall.shake = f -> { shake = Math.max(shake, f); flash = Math.max(flash, f / 25f); };
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dragonfall.ability",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_R, KeyMapping.Category.MISC));
        KeyMapping breath = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.dragonfall.breath",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_G, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && breath.isDown() && mc.player.getVehicle() instanceof DragonEntity && mc.player.tickCount % 3 == 0)
                ClientPlayNetworking.send(Armor.Breath.INSTANCE);
            while (key.consumeClick()) if (mc.player != null) ClientPlayNetworking.send(Armor.Trigger.INSTANCE);
            if (mc.player == null || mc.isPaused()) return;
            // undo last tick's offset before adding the new one, so shaking never moves your aim
            float offset = shake > 0.05f ? (mc.player.tickCount % 2 == 0 ? 1 : -1) * shake * 0.35f : 0;
            mc.player.setXRot(mc.player.getXRot() - applied + offset);
            applied = offset;
            shake *= 0.72f;
            flash *= 0.75f;
        });
        HudElementRegistry.addLast(Dragonfall.id("fx"), (graphics, delta) -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            int w = graphics.guiWidth(), h = graphics.guiHeight();
            if (flash > 0.04f) graphics.fill(0, 0, w, h, (int) (Math.min(flash, 0.35f) * 255) << 24 | 0xFFE0B0);
            if (player.getVehicle() instanceof DragonEntity d) { // mount panel: health, breath
                int x = w / 2 - 40, y = h - 72;
                graphics.fill(x, y, x + 80, y + 3, 0xA0000000);
                graphics.fill(x, y, x + (int) (80 * d.getHealth() / d.getMaxHealth()), y + 3, 0xFFD8453A);
                graphics.fill(x, y + 5, x + 80, y + 8, 0xA0000000);
                graphics.fill(x, y + 5, x + (int) (80 * d.breathLeft()), y + 8, 0xFF4FC3FF);
            }
            Armor.Set set = Armor.worn(player);
            if (set == null) return;
            float cd = player.getCooldowns().getCooldownPercent(player.getItemBySlot(EquipmentSlot.CHEST), 0);
            int x = w / 2 - 40, y = h - 62;
            graphics.fill(x, y, x + 80, y + 4, 0xA0000000);
            graphics.fill(x, y, x + (int) (80 * (1 - cd)), y + 4, cd > 0 ? 0xFF808080 : 0xFFFFC23C);
        });
    }
}
