package de.luis.endreise;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class EndreiseClient implements ClientModInitializer {
	private static final KeyMapping.Category KATEGORIE = KeyMapping.Category.register(
			Identifier.fromNamespaceAndPath("endreise", "endreise"));

	private static KeyMapping taste(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.endreise." + name, InputConstants.Type.KEYBOARD, code, KATEGORIE));
	}

	@Override
	public void onInitializeClient() {
		KeyMapping karte = taste("karte", InputConstants.KEY_K);
		KeyMapping weiter = taste("weiter", InputConstants.KEY_N);
		KeyMapping respawn = taste("respawn", InputConstants.KEY_H);
		Minimap minimap = new Minimap();

		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("endreise", "minimap"),
				(graphics, deltaTracker) -> minimap.zeichnen(graphics));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (karte.consumeClick()) {
				minimap.sichtbar = !minimap.sichtbar;
			}
			while (weiter.consumeClick()) {
				MinecraftServer server = client.getSingleplayerServer();
				if (server != null) {
					server.execute(Endreise::naechsteStadt);
				}
			}
			while (respawn.consumeClick()) {
				respawnSetzen(client);
			}
			minimap.tick(client);
		});
	}

	private static void respawnSetzen(Minecraft client) {
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null || client.player == null) {
			return;
		}
		var id = client.player.getUUID();
		server.execute(() -> {
			ServerPlayer spieler = server.getPlayerList().getPlayer(id);
			if (spieler != null) {
				Endreise.respawnSetzen(spieler);
			}
		});
	}
}
