package de.superhero;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Speichert pro Spieler, welcher Held er ist (bleibt nach Tod/Neustart erhalten). */
public class HeroState extends PersistentState {
    public final Map<UUID, Integer> heroes = new HashMap<>();

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtCompound c = new NbtCompound();
        for (Map.Entry<UUID, Integer> e : heroes.entrySet()) {
            c.putInt(e.getKey().toString(), e.getValue());
        }
        nbt.put("heroes", c);
        return nbt;
    }

    public static HeroState fromNbt(NbtCompound nbt) {
        HeroState s = new HeroState();
        NbtCompound c = nbt.getCompound("heroes");
        for (String k : c.getKeys()) {
            try {
                s.heroes.put(UUID.fromString(k), c.getInt(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return s;
    }

    public static HeroState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
            .getOrCreate(HeroState::fromNbt, HeroState::new, "superhero_heroes");
    }
}
