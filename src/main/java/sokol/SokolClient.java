package sokol;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class SokolClient implements ClientModInitializer {
    static final String[] NAMES = {"Руки", "Ноги", "Туловище", "Весь костюм", "Снять", "Луч", "Полёт вкл/выкл"};
    static final int[] KEYS = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V,
            GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G};
    static final KeyBinding[] binds = new KeyBinding[KEYS.length];
    static int energy = 100;

    public void onInitializeClient() {
        for (int i = 0; i < KEYS.length; i++)
            binds[i] = KeyBindingHelper.registerKeyBinding(
                    new KeyBinding("key.sokol." + i, InputUtil.Type.KEYSYM, KEYS[i], "category.sokol"));
        ClientPlayNetworking.registerGlobalReceiver(EnergyPayload.ID, (p, ctx) -> energy = p.energy());
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            for (int i = 0; i < binds.length; i++)
                while (binds[i].wasPressed())
                    if (c.player != null) ClientPlayNetworking.send(new ActionPayload(i));
        });
        HudRenderCallback.EVENT.register((ctx, counter) -> {
            MinecraftClient c = MinecraftClient.getInstance();
            if (c.options.hudHidden || c.player == null) return;
            int y = 6;
            ctx.drawTextWithShadow(c.textRenderer, "СОКОЛ  энергия " + energy + "%", 6, y, 0x55DDFF);
            for (int i = 0; i < binds.length; i++) {
                y += 11;
                String line = "[" + binds[i].getBoundKeyLocalizedText().getString() + "] " + NAMES[i];
                ctx.drawTextWithShadow(c.textRenderer, line, 6, y, 0xFFFFFF);
            }
        });
    }
}
