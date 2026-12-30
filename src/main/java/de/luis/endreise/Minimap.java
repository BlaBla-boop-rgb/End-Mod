package de.luis.endreise;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** Karte oben links, Norden ist oben. */
public class Minimap {
	private static final int FELDER = 48;
	private static final int PIXEL = 2;
	private static final int BLOECKE = 3;
	private static final int GROESSE = FELDER * PIXEL;
	private static final int RAND = 6;

	private static final int LEERE = 0xFF120C1C;
	private static final int RAHMEN = 0xFF8E5BC7;
	private static final int STADT = 0xFFFF55FF;
	private static final int RESPAWN = 0xFF55FF55;
	private static final int WEISS = 0xFFFFFFFF;
	private static final String[] PFEILE = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

	public boolean sichtbar = true;
	private final int[] farben = new int[FELDER * FELDER];
	private int zaehler;
	private boolean bereit;

	public void tick(Minecraft client) {
		// Im Nether würde man nur die Decke sehen.
		if (!sichtbar || client.player == null || client.level == null || client.level.dimension() == Level.NETHER) {
			bereit = false;
			return;
		}
		if (bereit && ++zaehler % 5 != 0) {
			return;
		}
		ClientLevel level = client.level;
		int startX = (Math.floorDiv(client.player.blockPosition().getX(), BLOECKE) - FELDER / 2) * BLOECKE;
		int startZ = (Math.floorDiv(client.player.blockPosition().getZ(), BLOECKE) - FELDER / 2) * BLOECKE;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int spalte = 0; spalte < FELDER; spalte++) {
			int x = startX + spalte * BLOECKE;
			int hoeheNord = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, startZ - BLOECKE);
			for (int zeile = 0; zeile < FELDER; zeile++) {
				int z = startZ + zeile * BLOECKE;
				int hoehe = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				int farbe = LEERE;
				if (hoehe > level.getMinY()) {
					pos.set(x, hoehe - 1, z);
					int grund = level.getBlockState(pos).getMapColor(level, pos).col;
					if (grund != 0) {
						farbe = schattieren(grund, hoehe > hoeheNord ? 255 : hoehe < hoeheNord ? 180 : 220);
					}
				}
				farben[zeile * FELDER + spalte] = farbe;
				hoeheNord = hoehe;
			}
		}
		bereit = true;
	}

	private static int schattieren(int farbe, int licht) {
		int r = (farbe >> 16 & 255) * licht / 255;
		int g = (farbe >> 8 & 255) * licht / 255;
		int b = (farbe & 255) * licht / 255;
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	public void zeichnen(GuiGraphicsExtractor g) {
		Minecraft client = Minecraft.getInstance();
		if (!bereit || !sichtbar || client.player == null || client.level == null) {
			return;
		}
		g.fill(RAND - 1, RAND - 1, RAND + GROESSE + 1, RAND + GROESSE + 1, RAHMEN);
		g.fill(RAND, RAND, RAND + GROESSE, RAND + GROESSE, LEERE);

		// Gleiche Farben nebeneinander in einem Stück zeichnen.
		for (int zeile = 0; zeile < FELDER; zeile++) {
			int von = 0;
			for (int spalte = 1; spalte <= FELDER; spalte++) {
				int farbe = farben[zeile * FELDER + von];
				if (spalte == FELDER || farben[zeile * FELDER + spalte] != farbe) {
					if (farbe != LEERE) {
						g.fill(RAND + von * PIXEL, RAND + zeile * PIXEL, RAND + spalte * PIXEL, RAND + (zeile + 1) * PIXEL, farbe);
					}
					von = spalte;
				}
			}
		}

		double x = client.player.getX();
		double z = client.player.getZ();
		float yaw = client.player.getYRot();
		boolean imEnd = client.level.dimension() == Level.END;
		boolean eigeneWelt = client.getSingleplayerServer() != null;

		Speicher.Punkt punkt = Endreise.respawnPunkt;
		if (imEnd && eigeneWelt && punkt != null) {
			markieren(g, punkt.x() - x, punkt.z() - z, RESPAWN);
		}
		Staedte.Platz stadt = Endreise.ziel;
		if (imEnd && eigeneWelt && stadt != null) {
			weg(g, stadt.blockX() - x, stadt.blockZ() - z);
			markieren(g, stadt.blockX() - x, stadt.blockZ() - z, STADT);
		}

		// Spieler mit Blickrichtung
		int mitte = RAND + GROESSE / 2;
		double winkel = Math.toRadians(yaw);
		for (int i = 2; i <= 6; i++) {
			int px = mitte + (int) Math.round(-Math.sin(winkel) * i);
			int py = mitte + (int) Math.round(Math.cos(winkel) * i);
			g.fill(px, py, px + 1, py + 1, WEISS);
		}
		g.fill(mitte - 1, mitte - 1, mitte + 2, mitte + 2, WEISS);

		if (imEnd && eigeneWelt) {
			int textY = RAND + GROESSE + 4;
			if (stadt != null) {
				double dx = stadt.blockX() - x;
				double dz = stadt.blockZ() - z;
				int abstand = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
				g.text(client.font, pfeil(dx, dz, yaw) + " Endstadt: " + abstand + " m", RAND, textY, STADT, true);
				g.text(client.font, "X " + stadt.blockX() + "  Z " + stadt.blockZ(), RAND, textY + 10, 0xFFBBBBBB, true);
			} else {
				g.text(client.font, Endreise.sucht ? "Suche Endstadt ..." : "Keine Endstadt in der Nähe", RAND, textY, 0xFFBBBBBB, true);
			}
		}
	}

	/** Pfeil aus Sicht des Spielers: ↑ heißt geradeaus. */
	static String pfeil(double dx, double dz, float yaw) {
		double zielYaw = Math.toDegrees(Math.atan2(-dx, dz));
		return PFEILE[Math.floorMod((int) Math.round((zielYaw - yaw) / 45.0), 8)];
	}

	private static double kuerzen(double dx, double dz) {
		double grenze = GROESSE / 2.0 - 3;
		double groesster = Math.max(Math.abs(dx), Math.abs(dz)) * PIXEL / BLOECKE;
		return (groesster > grenze ? grenze / groesster : 1.0) * PIXEL / BLOECKE;
	}

	private static void markieren(GuiGraphicsExtractor g, double dx, double dz, int farbe) {
		double faktor = kuerzen(dx, dz);
		int px = RAND + GROESSE / 2 + (int) Math.round(dx * faktor);
		int py = RAND + GROESSE / 2 + (int) Math.round(dz * faktor);
		g.fill(px - 3, py - 3, px + 3, py + 3, 0xFF000000);
		g.fill(px - 2, py - 2, px + 2, py + 2, farbe);
	}

	/** Gepunktete Linie vom Spieler zur Stadt. */
	private static void weg(GuiGraphicsExtractor g, double dx, double dz) {
		double faktor = kuerzen(dx, dz);
		double wegX = dx * faktor;
		double wegZ = dz * faktor;
		int schritte = (int) (Math.sqrt(wegX * wegX + wegZ * wegZ) / 4);
		for (int i = 2; i < schritte; i++) {
			int px = RAND + GROESSE / 2 + (int) Math.round(wegX * i / schritte);
			int py = RAND + GROESSE / 2 + (int) Math.round(wegZ * i / schritte);
			g.fill(px, py, px + 2, py + 2, STADT);
		}
	}
}
