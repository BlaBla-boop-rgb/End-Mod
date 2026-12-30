package de.luis.endreise;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Mögliche Plätze für Endstädte (Werte aus Minecraft 26.3: structure_set/end_cities). */
public final class Staedte {
	private static final int ABSTAND = 20;
	private static final int TRENNUNG = 11;
	private static final long SALZ = 10387313L;
	/** Suchweite in Feldern zu je 320 Blöcken. */
	private static final int FELDER = 10;

	private Staedte() {
	}

	public record Platz(int chunkX, int chunkZ) {
		public int blockX() {
			return chunkX * 16 + 8;
		}

		public int blockZ() {
			return chunkZ * 16 + 8;
		}

		public double abstandQuadrat(double x, double z) {
			double dx = blockX() - x;
			double dz = blockZ() - z;
			return dx * dx + dz * dz;
		}
	}

	static Platz imFeld(long seed, int feldX, int feldZ) {
		Random zufall = new Random(feldX * 341873128712L + feldZ * 132897987541L + seed + SALZ);
		int breite = ABSTAND - TRENNUNG;
		int x = (zufall.nextInt(breite) + zufall.nextInt(breite)) / 2;
		int z = (zufall.nextInt(breite) + zufall.nextInt(breite)) / 2;
		return new Platz(feldX * ABSTAND + x, feldZ * ABSTAND + z);
	}

	/** Alle möglichen Plätze in der Umgebung, der nächste zuerst. */
	public static List<Platz> umgebung(long seed, double x, double z) {
		int mitteX = Math.floorDiv((int) Math.floor(x), ABSTAND * 16);
		int mitteZ = Math.floorDiv((int) Math.floor(z), ABSTAND * 16);
		List<Platz> liste = new ArrayList<>();
		for (int dx = -FELDER; dx <= FELDER; dx++) {
			for (int dz = -FELDER; dz <= FELDER; dz++) {
				Platz platz = imFeld(seed, mitteX + dx, mitteZ + dz);
				long cx = platz.chunkX();
				long cz = platz.chunkZ();
				// Auf der Hauptinsel und in der Leere darum gibt es keine Städte.
				if (cx * cx + cz * cz > 4096L) {
					liste.add(platz);
				}
			}
		}
		liste.sort(Comparator.comparingDouble(platz -> platz.abstandQuadrat(x, z)));
		return liste;
	}
}
