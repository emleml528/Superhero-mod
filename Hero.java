package de.superhero;

/** Die 5 Helden mit je 2 Kräften und 2 Passiven. */
public enum Hero {
    SOLARIS("solaris", "Solaris", 0xFFC933, "Hüter des Himmels",
        "Ein Wesen aus Sonnenlicht. Er herrscht über den Himmel und brennt alles nieder, was ihn ansieht.",
        new Power("Flug", Type.TOGGLE, 0.12f, 10, "FLY",
            "Umschalten: Fliege frei durch die Luft. Sprinten im Flug = Turbo. Energie wird nur im Flug verbraucht, am Boden nicht."),
        new Power("Laseraugen", Type.HOLD, 0.7f, 0, "LASER",
            "Gedrückt halten: Ein glühender Strahl (48 Blöcke) verbrennt Mobs und setzt Blöcke in Brand."),
        new Passive("Sonnenkraft", "Stärke I"),
        new Passive("Sonnenheilung", "Regeneration bei Tageslicht unter freiem Himmel")),

    PHANTOM("phantom", "Phantom", 0xB070FF, "Geist zwischen den Wänden",
        "Ein Schatten, den keine Mauer aufhält. Er kommt und geht, ohne dass ihn jemand bemerkt.",
        new Power("Phasen", Type.TOGGLE, 0.25f, 10, "PHASE",
            "Umschalten: Gehe und fliege durch Blöcke. Aus gehts nur in freiem Raum, sonst bringt dich das Phantom nach oben."),
        new Power("Schatten", Type.TOGGLE, 0.08f, 10, "INVIS",
            "Umschalten: Werde komplett unsichtbar (inkl. Rüstung). Mobs bemerken dich kaum noch."),
        new Passive("Nachtauge", "Dauerhafte Nachtsicht"),
        new Passive("Schattenschritt", "Geschwindigkeit I")),

    TITAN("titan", "Titan", 0xE0703A, "Unaufhaltsame Naturgewalt",
        "Pure Muskelkraft. Wo er landet, bebt der Boden, und kein Gegner bleibt stehen.",
        new Power("Bodenschlag", Type.INSTANT, 25f, 60, "SLAM",
            "Am Boden: Schockwelle in der Umgebung. In der Luft: Sturzflug nach unten, je höher du fällst desto stärker der Einschlag."),
        new Power("Titansprung", Type.INSTANT, 15f, 40, "JUMP",
            "Katapultiere dich in Blickrichtung weit durch die Luft. Du nimmst bei der Landung keinen Fallschaden."),
        new Passive("Titanenhaut", "Resistenz I"),
        new Passive("Riesenherz", "+6 zusätzliche Herzen")),

    BLITZ("blitz", "Blitz", 0x4FD8FF, "Der Sturm in Person",
        "Schneller als der Donner. Er rast durch die Welt und ruft die Gewalt des Gewitters.",
        new Power("Blitzschritt", Type.INSTANT, 12f, 25, "DASH",
            "Teleportiere dich bis zu 14 Blöcke in Blickrichtung. Gegner auf dem Weg werden vom Strom getroffen."),
        new Power("Donnerschlag", Type.INSTANT, 40f, 80, "THUNDER",
            "Rufe einen Blitz auf das anvisierte Ziel (bis 60 Blöcke). Du brauchst ein Ziel im Blick."),
        new Passive("Windlauf", "Geschwindigkeit II"),
        new Passive("Sturmreflexe", "Eile II (schnelleres Abbauen)")),

    INFERNO("inferno", "Inferno", 0xFF4A1F, "Lebendes Feuer",
        "Sein Blut ist Lava. Er schleudert Feuerbälle und hüllt sich in eine brennende Aura.",
        new Power("Feuerball", Type.INSTANT, 15f, 15, "FIREBALL",
            "Schleudere einen explosiven Feuerball in Blickrichtung."),
        new Power("Flammenaura", Type.TOGGLE, 0.35f, 20, "AURA",
            "Umschalten: Eine Feuerhülle um dich herum verbrennt alle Lebewesen in 4 Blöcken Umkreis."),
        new Passive("Feuerblut", "Feuerresistenz (auch in Lava)"),
        new Passive("Glutherz", "+2 zusätzliche Herzen"));

    public enum Type { TOGGLE, HOLD, INSTANT }

    /** cost: bei TOGGLE/HOLD Energie pro Tick, bei INSTANT einmalig. */
    public record Power(String name, Type type, float cost, int cooldown, String icon, String desc) {}

    public record Passive(String name, String desc) {}

    public final String id, title, tagline, description;
    public final int color;
    public final Power[] powers;
    public final Passive[] passives;

    Hero(String id, String title, int color, String tagline, String description,
         Power p1, Power p2, Passive a, Passive b) {
        this.id = id;
        this.title = title;
        this.color = color;
        this.tagline = tagline;
        this.description = description;
        this.powers = new Power[]{p1, p2};
        this.passives = new Passive[]{a, b};
    }

    public static Hero byId(String s) {
        for (Hero h : values()) if (h.id.equalsIgnoreCase(s)) return h;
        return null;
    }

    public static Hero byIndex(int i) {
        Hero[] v = values();
        return (i >= 0 && i < v.length) ? v[i] : null;
    }
}
