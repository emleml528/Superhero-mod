package de.superhero.client;

import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

/** 8x8-Pixelicons für die Kräfte (keine Texturen nötig). */
public final class Icons {
    private static final Map<String, String[]> M = new HashMap<>();

    private static void add(String id, String rows) {
        M.put(id, rows.split("/"));
    }

    static {
        add("FLY",      "...##.../..####../.######./########/...##.../...##.../..####../........");
        add("LASER",    "......../.######./#..##..#/#.####.#/#..##..#/.######./......../........");
        add("PHASE",    "..####../.######./##.##.##/########/########/########/##.##.##/#..##..#");
        add("INVIS",    "#.#.#.#./.......#/#......./.......#/#......./.......#/#.#.#.#./........");
        add("SLAM",     "...##.../...##.../...##.../########/.######./..####../########/........");
        add("JUMP",     "...##.../..####../.##..##./##....##/...##.../..####../.##..##./##....##");
        add("DASH",     "....###./...###../..###.../.#######/#######./...###../..##..../.#......");
        add("THUNDER",  "..#####./..####../...###../..#####./....###./....##../...#..../..#.....");
        add("FIREBALL", "......##/....####/...#####/..######/..######/...####./....##../........");
        add("AURA",     "...#..../..##.#../..####.#/.#######/########/.#######/..#####./...###..");
    }

    public static void draw(DrawContext c, String id, int x, int y, int scale, int color) {
        String[] rows = M.get(id);
        if (rows == null) return;
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                if (rows[j].charAt(i) == '#') {
                    c.fill(x + i * scale, y + j * scale, x + (i + 1) * scale, y + (j + 1) * scale, color);
                }
            }
        }
    }

    private Icons() {}
}
