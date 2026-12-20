package de.superhero.client;

import de.superhero.Hero;
import de.superhero.HeroManager;
import de.superhero.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import org.lwjgl.glfw.GLFW;

public class SuperheroClient implements ClientModInitializer {
    public static final KeyBinding[] KEYS = new KeyBinding[2];
    public static KeyBinding MENU;
    private static final boolean[] LAST = new boolean[2];

    @Override
    public void onInitializeClient() {
        // R, G, H sind in Vanilla 1.20.1 unbelegt (und im Menü änderbar)
        KEYS[0] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.superhero.power1",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.superhero"));
        KEYS[1] = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.superhero.power2",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.superhero"));
        MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.superhero.menu",
            InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.superhero"));

        HudRenderCallback.EVENT.register(HeroHud::render);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            ClientHeroData.tick();
            for (int i = 0; i < 2; i++) {
                boolean down = KEYS[i].isPressed();
                if (down != LAST[i]) {
                    LAST[i] = down;
                    PacketByteBuf b = PacketByteBufs.create();
                    b.writeByte(i);
                    b.writeBoolean(down);
                    ClientPlayNetworking.send(Net.PRESS, b);
                }
            }
            while (MENU.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new HeroScreen());
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(Net.SYNC, (client, handler, buf, sender) -> {
            int heroIdx = buf.readInt();
            float energy = buf.readFloat();
            int[] cd = new int[2], cdMax = new int[2];
            boolean[] act = new boolean[2];
            for (int i = 0; i < 2; i++) {
                cd[i] = buf.readShort();
                cdMax[i] = buf.readShort();
                act[i] = buf.readBoolean();
            }
            boolean phase = buf.readBoolean();
            client.execute(() -> {
                ClientHeroData.hero = Hero.byIndex(heroIdx);
                ClientHeroData.energy = energy;
                for (int i = 0; i < 2; i++) {
                    ClientHeroData.cd[i] = cd[i];
                    ClientHeroData.cdMax[i] = cdMax[i];
                    ClientHeroData.active[i] = act[i];
                }
                if (client.player != null) {
                    if (phase) HeroManager.PHASING.add(client.player.getUuid());
                    else HeroManager.PHASING.remove(client.player.getUuid());
                }
            });
        });
    }
}
