package dev.unlimitedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.unlimitedvoid.MissionStation;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.network.MissionNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class MissionScreen extends Screen {
    private static final String PREFIX = "mission.unlimitedvoid.station.";
    private static final KeyMapping KEY = new KeyMapping(
            "key.unlimitedvoid.missions", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "category.unlimitedvoid");
    private final boolean inside;
    private int left;
    private int top;
    private int panelWidth;

    private MissionScreen(boolean inside) {
        super(Component.translatable("screen.unlimitedvoid.missions"));
        this.inside = inside;
    }

    @Override protected void init() {
        panelWidth = Math.min(width - 24, 272);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight()) / 2;
        Component label = Component.translatable(PREFIX + (inside ? "menu_leave" : "menu_enter"));
        addRenderableWidget(Button.builder(label, button -> {
            MissionNetwork.request(!inside);
            onClose();
        }).bounds(left + 14, top + 100, panelWidth - 28, 20).build());
        if (!inside) {
            addRenderableWidget(Button.builder(Component.translatable("mission.unlimitedvoid.vault.title"), button -> {
                MissionNetwork.request(MissionNetwork.MissionAction.VAULT);
                onClose();
            }).bounds(left + 14, top + 126, panelWidth - 28, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("mission.unlimitedvoid.soul.title"), button -> {
                MissionNetwork.request(MissionNetwork.MissionAction.SOUL);
                onClose();
            }).bounds(left + 14, top + 152, panelWidth - 28, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("screen.unlimitedvoid.workshop"),
                    button -> minecraft.setScreen(new WorkshopScreen(this)))
                    .bounds(left + 14, top + 178, panelWidth - 28, 20).build());
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left, top, left + panelWidth, top + panelHeight(), 0xEF151322);
        graphics.fill(left, top, left + panelWidth, top + 2, 0xFFB196F2);
        graphics.drawString(font, title, left + 14, top + 13, 0xFFCAB4FC);
        graphics.drawString(font, Component.translatable(PREFIX + "title"), left + 14, top + 32, 0xFFFFFFFF);
        String description = inside ? "menu_exit_hint" : "menu_description";
        graphics.drawWordWrap(font, Component.translatable(PREFIX + description), left + 14, top + 50,
                panelWidth - 28, 0xFFD1CBDC);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override public boolean isPauseScreen() { return false; }

    private int panelHeight() { return inside ? 134 : 212; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        while (KEY.consumeClick()) {
            if (minecraft.player != null && minecraft.level != null && minecraft.screen == null) {
                minecraft.setScreen(new MissionScreen(minecraft.level.dimension() == MissionStation.DIMENSION));
            }
        }
    }

    @Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class MissionKeyRegistration {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) { event.register(KEY); }
    }
}
