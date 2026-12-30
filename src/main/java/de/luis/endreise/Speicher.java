package de.luis.endreise;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

/** Besuchte Städte und Respawnpunkt, gespeichert im Ordner der Welt. */
public final class Speicher {
	public record Punkt(double x, double y, double z, float yaw) {
	}

	private final Path datei;
	public final Set<Staedte.Platz> besucht = new HashSet<>();
	public Punkt respawn;

	public Speicher(Path datei) {
		this.datei = datei;
		if (!Files.exists(datei)) {
			return;
		}
		try (Reader leser = Files.newBufferedReader(datei)) {
			Properties werte = new Properties();
			werte.load(leser);
			for (String stadt : werte.getProperty("besucht", "").split(";")) {
				if (!stadt.isBlank()) {
					String[] teile = stadt.split(",");
					besucht.add(new Staedte.Platz(Integer.parseInt(teile[0]), Integer.parseInt(teile[1])));
				}
			}
			String punkt = werte.getProperty("respawn", "");
			if (!punkt.isBlank()) {
				String[] teile = punkt.split(",");
				respawn = new Punkt(Double.parseDouble(teile[0]), Double.parseDouble(teile[1]),
						Double.parseDouble(teile[2]), Float.parseFloat(teile[3]));
			}
		} catch (IOException | RuntimeException fehler) {
			System.err.println("[Endreise] Konnte " + datei + " nicht lesen: " + fehler);
		}
	}

	public void speichern() {
		Properties werte = new Properties();
		StringBuilder staedte = new StringBuilder();
		for (Staedte.Platz platz : besucht) {
			staedte.append(platz.chunkX()).append(',').append(platz.chunkZ()).append(';');
		}
		werte.setProperty("besucht", staedte.toString());
		if (respawn != null) {
			werte.setProperty("respawn", respawn.x() + "," + respawn.y() + "," + respawn.z() + "," + respawn.yaw());
		}
		try (Writer schreiber = Files.newBufferedWriter(datei)) {
			werte.store(schreiber, "Endreise");
		} catch (IOException fehler) {
			System.err.println("[Endreise] Konnte " + datei + " nicht speichern: " + fehler);
		}
	}
}
