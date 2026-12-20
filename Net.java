package de.superhero;

import net.minecraft.util.Identifier;

public final class Net {
    /** Client -> Server: Taste gedrückt/losgelassen (byte slot, boolean down) */
    public static final Identifier PRESS = new Identifier("superhero", "press");
    /** Server -> Client: Zustand des Helden */
    public static final Identifier SYNC = new Identifier("superhero", "sync");
    private Net() {}
}
