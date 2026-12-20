package de.superhero.client;

import de.superhero.Hero;
import de.superhero.HeroManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;

/** HUD unten rechts: Heldenname, Energieleiste, 2 Kraft-Slots mit Cooldown. */
public final class HeroHud {
    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Hero h = ClientHeroData.hero;
        if (h == null || mc.player == null || mc.options.hudHidden) return;
        TextRenderer tr = mc.textRenderer;

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        int w = 142, ph = 70;
        int x = sw - w - 6, y = sh - ph - 6;
        int col = 0xFF000000 | h.color;
        int dim = 0xFF000000 | (((h.color >> 16 & 0xFF) / 2) << 16) | (((h.color >> 8 & 0xFF) / 2) << 8) | ((h.color & 0xFF) / 2);

        // Panel
        ctx.fill(x, y, x + w, y + ph, 0x99000000);
        ctx.fill(x, y, x + w, y + 1, col);
        ctx.fill(x, y + ph - 1, x + w, y + ph, col);
        ctx.fill(x, y, x + 1, y + ph, col);
        ctx.fill(x + w - 1, y, x + w, y + ph, col);

        // Name
        ctx.drawTextWithShadow(tr, h.title.toUpperCase(), x + 5, y + 4, col);

        // Energie
        float en = Math.max(0, Math.min(100, ClientHeroData.energy));
        int bx = x + 5, by = y + 15, bw = w - 10, bh = 10;
        ctx.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, 0xFF000000);
        ctx.fill(bx, by, bx + bw, by + bh, 0xFF222222);
        int fillW = (int) (bw * en / 100f);
        boolean low = en < 15f;
        int barCol = low && (System.currentTimeMillis() / 150 % 2 == 0) ? 0xFFFF3030 : col;
        ctx.fill(bx, by, bx + fillW, by + bh, barCol);
        ctx.fill(bx, by, bx + fillW, by + 2, 0x55FFFFFF);
        ctx.drawCenteredTextWithShadow(tr, "ENERGIE " + (int) en, bx + bw / 2, by + 1, 0xFFFFFFFF);

        // Kraft-Slots
        for (int i = 0; i < 2; i++) {
            Hero.Power pw = h.powers[i];
            int sx = x + 5 + i * 68, sy = y + 30;
            boolean act = ClientHeroData.active[i];
            int border;
            if (act) {
                int a = (int) (Math.sin(System.currentTimeMillis() / 120.0) * 40 + 215);
                border = (a << 24) | 0xFFFFFF;
            } else {
                border = dim;
            }
            ctx.fill(sx - 1, sy - 1, sx + 27, sy + 27, border);
            ctx.fill(sx, sy, sx + 26, sy + 26, act ? 0xFF2A2A2A : 0xFF111111);
            Icons.draw(ctx, pw.icon(), sx + 1, sy + 1, 3, act ? 0xFFFFFFFF : col);
            int cdMax = Math.max(1, ClientHeroData.cdMax[i]);
            if (ClientHeroData.cd[i] > 0) {
                int hgt = (int) (26f * ClientHeroData.cd[i] / cdMax);
                ctx.fill(sx, sy, sx + 26, sy + Math.min(26, hgt), 0xAA000000);
            } else if (pw.type() == Hero.Type.INSTANT && ClientHeroData.energy < pw.cost()) {
                ctx.fill(sx, sy, sx + 26, sy + 26, 0x88400000);
            }

            String key = SuperheroClient.KEYS[i].getBoundKeyLocalizedText().getString();
            ctx.drawTextWithShadow(tr, "[" + key + "]", sx + 30, sy + 2, 0xFFFFFFFF);
            String state;
            int stCol = 0xFFAAAAAA;
            if (act) {
                state = pw.type() == Hero.Type.TOGGLE ? "AN" : "AKTIV";
                stCol = 0xFF55FF55;
            } else if (ClientHeroData.cd[i] > 0) {
                state = String.format("%.1fs", ClientHeroData.cd[i] / 20f);
                stCol = 0xFFFF7777;
            } else if (pw.type() == Hero.Type.INSTANT) {
                state = (int) pw.cost() + " EN";
            } else {
                state = pw.type() == Hero.Type.HOLD ? "HALTEN" : "BEREIT";
            }
            ctx.drawTextWithShadow(tr, state, sx + 30, sy + 14, stCol);
            ctx.drawTextWithShadow(tr, pw.name(), sx, sy + 31, 0xFFDDDDDD);
        }

        // Phasen-Warnung
        if (HeroManager.PHASING.contains(mc.player.getUuid())) {
            ctx.drawCenteredTextWithShadow(tr, "PHASEN AKTIV", sw / 2, sh / 2 + 24, 0xFFB070FF);
        }
    }

    private HeroHud() {}
}
