package de.luis.endreise;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;

/** Teil, der in der eigenen Welt (interner Server) läuft. */
public class Endreise implements ModInitializer {
	/** Ab hier gilt eine Stadt als erreicht. */
	private static final double ERREICHT = 48;
	/** Erst so weit weg von einer erreichten Stadt zeigt die Karte die nächste. */
	private static final double VERLASSEN = 160;

	// Wird von der Minimap gelesen.
	public static volatile Staedte.Platz ziel;
	public static volatile boolean sucht;
	public static volatile Speicher.Punkt respawnPunkt;

	private static Speicher speicher;
	private static final Map<Staedte.Platz, Boolean> geprueft = new HashMap<>();
	private static final Map<UUID, Integer> wartendeRespawns = new HashMap<>();
	private static List<Staedte.Platz> umgebung = List.of();
	private static double umgebungX = Double.MAX_VALUE;
	private static double umgebungZ;

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			zuruecksetzen();
			speicher = new Speicher(server.getWorldPath(LevelResource.ROOT).resolve("endreise.properties"));
			respawnPunkt = speicher.respawn;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> zuruecksetzen());
		ServerTickEvents.END_SERVER_TICK.register(Endreise::tick);
		ServerPlayerEvents.AFTER_RESPAWN.register((alt, neu, lebt) -> {
			// "lebt" ist true beim Endportal: Dann geht es ganz normal nach Hause.
			if (!lebt && speicher != null && speicher.respawn != null && alt.level().dimension() == Level.END) {
				wartendeRespawns.put(neu.getUUID(), 2);
			}
		});
	}

	private static void zuruecksetzen() {
		speicher = null;
		ziel = null;
		sucht = false;
		respawnPunkt = null;
		geprueft.clear();
		wartendeRespawns.clear();
		umgebung = List.of();
		umgebungX = Double.MAX_VALUE;
	}

	private static void tick(MinecraftServer server) {
		if (speicher == null) {
			return;
		}
		respawnsAusfuehren(server);

		List<ServerPlayer> spieler = server.getPlayerList().getPlayers();
		ServerLevel end = server.getLevel(Level.END);
		if (spieler.isEmpty() || end == null || spieler.get(0).level().dimension() != Level.END) {
			ziel = null;
			sucht = false;
			return;
		}
		stadtSuchen(end, spieler.get(0).getX(), spieler.get(0).getZ());
	}

	private static void stadtSuchen(ServerLevel end, double x, double z) {
		Staedte.Platz aktuell = ziel;
		if (aktuell != null) {
			double abstand = Math.sqrt(aktuell.abstandQuadrat(x, z));
			if (abstand < ERREICHT && speicher.besucht.add(aktuell)) {
				speicher.speichern();
			}
			// In einer erreichten Stadt bleiben, bis man wieder wegfliegt.
			if (speicher.besucht.contains(aktuell) && abstand < VERLASSEN) {
				return;
			}
		}

		if (Math.abs(x - umgebungX) > 32 || Math.abs(z - umgebungZ) > 32) {
			umgebung = Staedte.umgebung(end.getSeed(), x, z);
			umgebungX = x;
			umgebungZ = z;
		}

		// Der Reihe nach vom nächsten Platz aus. Pro Tick wird höchstens ein neuer Platz geprüft.
		for (Staedte.Platz platz : umgebung) {
			if (speicher.besucht.contains(platz)) {
				continue;
			}
			Boolean vorhanden = geprueft.get(platz);
			if (vorhanden == null) {
				geprueft.put(platz, istStadt(end, platz));
				sucht = true;
				if (aktuell != null && speicher.besucht.contains(aktuell)) {
					ziel = null;
				}
				return;
			}
			if (vorhanden) {
				ziel = platz;
				sucht = false;
				return;
			}
		}
		ziel = null;
		sucht = false;
	}

	private static boolean istStadt(ServerLevel end, Staedte.Platz platz) {
		ChunkAccess chunk = end.getChunk(platz.chunkX(), platz.chunkZ(), ChunkStatus.STRUCTURE_STARTS, true);
		if (chunk == null) {
			return false;
		}
		for (StructureStart start : chunk.getAllStarts().values()) {
			if (start.isValid()) {
				return true;
			}
		}
		return false;
	}

	/** Taste: aktuelle Stadt abhaken und die nächste anzeigen. */
	public static void naechsteStadt() {
		Staedte.Platz aktuell = ziel;
		if (speicher != null && aktuell != null) {
			speicher.besucht.add(aktuell);
			speicher.speichern();
			ziel = null;
			sucht = true;
		}
	}

	/** Taste: Respawnpunkt an der Stelle setzen, an der man steht. */
	public static void respawnSetzen(ServerPlayer spieler) {
		if (speicher == null) {
			return;
		}
		if (spieler.level().dimension() != Level.END) {
			spieler.sendOverlayMessage(Component.literal("Das geht nur im End."));
			return;
		}
		if (!spieler.onGround()) {
			spieler.sendOverlayMessage(Component.literal("Stell dich dafür auf festen Boden."));
			return;
		}
		speicher.respawn = new Speicher.Punkt(spieler.getX(), spieler.getY(), spieler.getZ(), spieler.getYRot());
		speicher.speichern();
		respawnPunkt = speicher.respawn;
		spieler.sendOverlayMessage(Component.literal("Respawnpunkt im End gesetzt."));
	}

	private static void respawnsAusfuehren(MinecraftServer server) {
		if (wartendeRespawns.isEmpty()) {
			return;
		}
		wartendeRespawns.replaceAll((id, ticks) -> ticks - 1);
		List<UUID> faellig = wartendeRespawns.entrySet().stream().filter(e -> e.getValue() <= 0).map(Map.Entry::getKey).toList();
		for (UUID id : faellig) {
			wartendeRespawns.remove(id);
			ServerPlayer spieler = server.getPlayerList().getPlayer(id);
			ServerLevel end = server.getLevel(Level.END);
			Speicher.Punkt punkt = speicher.respawn;
			if (spieler == null || end == null || punkt == null) {
				continue;
			}
			BlockPos fuesse = BlockPos.containing(punkt.x(), punkt.y(), punkt.z());
			if (end.getBlockState(fuesse).isAir() && end.getBlockState(fuesse.below()).isAir()) {
				spieler.sendSystemMessage(Component.literal("Unter deinem Respawnpunkt im End ist kein Boden mehr."));
				continue;
			}
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
					"execute in minecraft:the_end run tp " + id + " " + zahl(punkt.x()) + " " + zahl(punkt.y()) + " "
							+ zahl(punkt.z()) + " " + zahl(punkt.yaw()) + " 0");
		}
	}

	/** Ohne Exponent und immer mit Punkt, sonst versteht der Befehl die Zahl nicht. */
	static String zahl(double wert) {
		return String.format(java.util.Locale.ROOT, "%.3f", wert);
	}
}
