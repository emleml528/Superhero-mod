package de.superhero.client;

import de.superhero.Hero;

/** Vom Server synchronisierter Zustand des lokalen Spielers. */
public final class ClientHeroData {
    public static Hero hero;
    public static float energy = 100f;
    public static final int[] cd = new int[2];
    public static final int[] cdMax = new int[2];
    public static final boolean[] active = new boolean[2];

    public static void tick() {
        for (int i = 0; i < 2; i++) if (cd[i] > 0) cd[i]--;
    }

    private ClientHeroData() {}
}
