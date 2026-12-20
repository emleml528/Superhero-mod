package de.superhero;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Arrays;

public class SuperheroMod implements ModInitializer {
    public static final String MOD_ID = "superhero";

    @Override
    public void onInitialize() {
        ModItems.init();

        ServerPlayNetworking.registerGlobalReceiver(Net.PRESS, (server, player, handler, buf, responseSender) -> {
            int slot = buf.readByte();
            boolean down = buf.readBoolean();
            server.execute(() -> HeroManager.press(player, slot, down));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                HeroManager.tick(p);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> HeroManager.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HeroManager.onLeave(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> HeroManager.onRespawn(newPlayer));

        // /hero set <held> | /hero clear   (nur für OPs, zum Testen)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(CommandManager.literal("hero")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.literal("set")
                    .then(CommandManager.argument("hero", StringArgumentType.word())
                        .suggests((ctx, b) -> CommandSource.suggestMatching(
                            Arrays.stream(Hero.values()).map(h -> h.id), b))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            Hero h = Hero.byId(StringArgumentType.getString(ctx, "hero"));
                            if (h == null) {
                                ctx.getSource().sendError(Text.literal("Unbekannter Held."));
                                return 0;
                            }
                            HeroManager.setHero(p, h, true);
                            return 1;
                        })))
                .then(CommandManager.literal("clear")
                    .executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        HeroManager.setHero(p, null, false);
                        ctx.getSource().sendFeedback(() -> Text.literal("Kräfte entfernt."), false);
                        return 1;
                    }))));
    }
}
