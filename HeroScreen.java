package de.superhero.client;

import de.superhero.Hero;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/** Heldenmenü (Taste H): Übersicht aller Helden, Kräfte, Passiven, Rezept. */
public class HeroScreen extends Screen {
    private int sel;

    public HeroScreen() {
        super(Text.literal("Superhelden"));
    }

    @Override
    protected void init() {
        Hero cur = ClientHeroData.hero;
        sel = cur == null ? 0 : cur.ordinal();
        int x = 20, y = 50;
        for (Hero h : Hero.values()) {
            addDrawableChild(ButtonWidget.builder(Text.literal(h.title), b -> sel = h.ordinal())
                .dimensions(x, y + h.ordinal() * 24, 110, 20).build());
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        renderBackground(ctx);
        super.render(ctx, mouseX, mouseY, delta);

        Hero h = Hero.byIndex(sel);
        Hero mine = ClientHeroData.hero;
        ctx.drawCenteredTextWithShadow(textRenderer, "S U P E R H E L D E N", width / 2, 16, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer,
            mine == null ? "Du hast noch keine Kräfte - trinke ein Superserum!" : "Dein Held: " + mine.title,
            width / 2, 30, mine == null ? 0xFFFF7777 : 0xFF000000 | mine.color);
        if (h == null) return;

        int col = 0xFF000000 | h.color;
        int px = 150, py = 44, pw = width - 170, ph = height - 84;
        ctx.fill(px, py, px + pw, py + ph, 0xAA000000);
        ctx.fill(px, py, px + 3, py + ph, col);

        int tx = px + 12, y = py + 8;
        ctx.getMatrices().push();
        ctx.getMatrices().scale(2f, 2f, 1f);
        ctx.drawTextWithShadow(textRenderer, h.title.toUpperCase(), tx / 2, y / 2, col);
        ctx.getMatrices().pop();
        if (h == mine) ctx.drawTextWithShadow(textRenderer, "DEIN HELD", px + pw - 60, y + 2, 0xFF55FF55);
        y += 22;
        ctx.drawTextWithShadow(textRenderer, h.tagline, tx, y, 0xFFAAAAAA);
        y += 12;
        y = wrap(ctx, h.description, tx, y, pw - 24, 0xFFDDDDDD) + 6;

        ctx.drawTextWithShadow(textRenderer, "KRÄFTE", tx, y, col);
        y += 12;
        for (int i = 0; i < 2; i++) {
            Hero.Power p = h.powers[i];
            ctx.fill(tx - 1, y - 1, tx + 25, y + 25, 0xFF000000 | (col & 0x7F7F7F) / 2);
            ctx.fill(tx, y, tx + 24, y + 24, 0xFF111111);
            Icons.draw(ctx, p.icon(), tx, y, 3, col);
            String key = SuperheroClient.KEYS[i].getBoundKeyLocalizedText().getString();
            String info = switch (p.type()) {
                case INSTANT -> "Kosten " + (int) p.cost() + " Energie, Abklingzeit " + String.format("%.1f", p.cooldown() / 20f) + "s";
                case TOGGLE -> "Umschalten, Verbrauch " + String.format("%.1f", p.cost() * 20) + " Energie/s";
                case HOLD -> "Halten, Verbrauch " + String.format("%.1f", p.cost() * 20) + " Energie/s";
            };
            ctx.drawTextWithShadow(textRenderer, "[" + key + "]  " + p.name(), tx + 32, y, 0xFFFFFFFF);
            ctx.drawTextWithShadow(textRenderer, info, tx + 32, y + 10, 0xFF888888);
            y = Math.max(y + 28, wrap(ctx, p.desc(), tx + 32, y + 21, pw - 60, 0xFFBBBBBB) + 4);
        }
        y += 2;
        ctx.drawTextWithShadow(textRenderer, "PASSIV", tx, y, col);
        y += 12;
        for (Hero.Passive pa : h.passives) {
            ctx.drawTextWithShadow(textRenderer, "+ " + pa.name() + ": " + pa.desc(), tx, y, 0xFFCCCCCC);
            y += 11;
        }

        ctx.drawCenteredTextWithShadow(textRenderer,
            "Rezept Superserum:  A D A / G B G / A D A   (A=Amethystsplitter, D=Diamant, G=Goldener Apfel, B=Glasflasche)",
            width / 2, height - 28, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(textRenderer,
            "Tasten ändern: Optionen > Steuerung > Superhelden   |   Erneut trinken = neuer Held",
            width / 2, height - 17, 0xFF777777);
    }

    private int wrap(DrawContext ctx, String s, int x, int y, int width, int color) {
        List<OrderedText> lines = textRenderer.wrapLines(Text.literal(s), width);
        for (OrderedText l : lines) {
            ctx.drawTextWithShadow(textRenderer, l, x, y, color);
            y += 10;
        }
        return y;
    }
}
