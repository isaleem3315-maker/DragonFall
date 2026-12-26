package dev.dragonfall;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Now and then a dragon crosses the sky, or descends on a village. */
final class Events {
    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 2400 != 0) return; // every two minutes
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!(p.level() instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || p.getRandom().nextInt(8) != 0) continue;
                boolean raid = l.isVillage(p.blockPosition()) && p.getRandom().nextInt(3) == 0;
                Species s = Species.values()[p.getRandom().nextInt(Species.values().length)];
                if (s == Species.SAND) continue; // does not fly
                DragonEntity d = Dragonfall.DRAGONS.get(s).create(l, EntitySpawnReason.EVENT);
                if (d == null) continue;
                double a = p.getRandom().nextDouble() * Math.PI * 2;
                Vec3 off = new Vec3(Math.cos(a) * 70, 35, Math.sin(a) * 70);
                Vec3 start = p.position().add(off);
                d.setPos(start.x, start.y, start.z);
                d.visit(raid ? p.position() : p.position().add(-off.x, 35, -off.z), raid);
                l.addFreshEntity(d);
                if (raid) p.sendSystemMessage(Component.literal("A dragon is attacking the village!"));
            }
        });
    }
}
