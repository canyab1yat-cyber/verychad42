package com.example.orbital.client;

import com.example.orbital.net.Packets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class OrbitalClient implements ClientModInitializer {
    public static final Map<Integer, ClientStrike> STRIKES = new LinkedHashMap<>();
    private static ClientWorld lastWorld;
    private static boolean sneakWasDown;

    /** Удар, чью катсцену сейчас смотрит этот игрок, или null. */
    public static ClientStrike cutscene() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !client.player.isAlive()) return null;
        for (ClientStrike s : STRIKES.values()) {
            if (!s.skipped && s.age < s.weapon.end && s.owner.equals(client.player.getUuid())) return s;
        }
        return null;
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Packets.StrikeStart.ID, (p, context) ->
                STRIKES.put(p.strikeId(), new ClientStrike(p.strikeId(), p.owner(), p.target(), p.from(), p.weapon())));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> STRIKES.clear());
        ClientTickEvents.END_CLIENT_TICK.register(OrbitalClient::tick);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(UfoRenderer::render);
    }

    private static void tick(MinecraftClient client) {
        if (client.world != lastWorld) {
            lastWorld = client.world;
            STRIKES.clear();
        }
        if (client.world == null || client.player == null || client.isPaused()) return;

        boolean sneak = client.options.sneakKey.isPressed();
        ClientStrike watching = cutscene();
        if (watching != null && watching.age > 20 && sneak && !sneakWasDown) {
            watching.skipped = true;
            ClientPlayNetworking.send(new Packets.CutsceneEnd(watching.id));
        }
        sneakWasDown = sneak;

        for (Iterator<ClientStrike> it = STRIKES.values().iterator(); it.hasNext(); ) {
            ClientStrike s = it.next();
            s.age++;
            StrikeEffects.tick(client, s);
            // Сообщаем на тик раньше, пока сервер ещё помнит удар.
            if (s.age == s.weapon.end - 2 && !s.skipped && s.owner.equals(client.player.getUuid())) {
                ClientPlayNetworking.send(new Packets.CutsceneEnd(s.id));
            }
            if (s.age > s.weapon.fadeOut) it.remove();
        }
    }
}
