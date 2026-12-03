package dev.unlimitedvoid.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.unlimitedvoid.TechniqueForm;
import dev.unlimitedvoid.SukunaProgression;
import dev.unlimitedvoid.UnlimitedVoid;
import dev.unlimitedvoid.network.TechniqueLoadoutNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT)
public final class TechniqueLoadoutClient {
    private static final KeyMapping SWITCH = new KeyMapping("key.unlimitedvoid.technique_switch",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.unlimitedvoid");
    private static TechniqueForm form = TechniqueForm.SELF;
    private static int slash, cleave, summon, flags;
    private static Object level;
    private static long received;

    public static boolean gojo() { return form == TechniqueForm.GOJO; }
    public static boolean sukuna() { return form == TechniqueForm.SUKUNA; }
    public static boolean self() { return form == TechniqueForm.SELF; }

    public static void receive(TechniqueForm next, int slashTicks, int cleaveTicks, int summonTicks, int passives) {
        if (form != next) LimitlessClient.suppressHeldKeys();
        form = next;
        slash = slashTicks;
        cleave = cleaveTicks;
        summon = summonTicks;
        flags = passives;
        var mc = Minecraft.getInstance();
        received = mc.level == null ? 0 : mc.level.getGameTime();
        level = mc.level;
    }

    private static int remaining(int ticks) {
        var currentLevel = Minecraft.getInstance().level;
        return Math.max(0, ticks - (int)(currentLevel == null ? 0 : currentLevel.getGameTime() - received));
    }

    private static String ready(int ticks) { return ticks > 0 ? (ticks + 19) / 20 + "秒" : "就绪"; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (level != mc.level) {
            receive(TechniqueForm.SELF, 0, 0, 0, 0);
            if (mc.player != null) TechniqueLoadoutNetwork.refresh();
        }
        while (SWITCH.consumeClick()) {
            if (mc.player == null || !mc.player.isAlive() || mc.player.isSpectator() || mc.screen != null || mc.isPaused()) continue;
            if (self()) mc.setScreen(new FormScreen());
            else TechniqueLoadoutNetwork.select(TechniqueForm.SELF);
        }
    }

    private static String passiveText() {
        if (flags == 0) return "暂无生效的被动";
        var text = new java.util.ArrayList<String>();
        if ((flags & 1) != 0) text.add("无下限");
        if ((flags & 2) != 0) text.add("六眼");
        if ((flags & 4) != 0) text.add("反转恢复");
        if ((flags & 8) != 0) text.add("咒力强化");
        return "被动：" + String.join(" · ", text);
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null) return;
        var g = event.getGuiGraphics();
        int color = self() ? 0xe3e3e3 : gojo() ? 0x9bdbff : 0xff9a9a;
        String key = self() ? "hud.unlimitedvoid.form_choose" : "hud.unlimitedvoid.form_leave";
        g.drawString(mc.font, Component.translatable(key, name(form), SWITCH.getTranslatedKeyMessage()), 8,
                self() ? 8 : 78, color, true);
        if (self()) return;
        g.drawString(mc.font, passiveText(), 8, 66, gojo() ? 0x8db8ca : 0xca9898, true);
        if (sukuna()) {
            g.drawString(mc.font, skillStatus("解 [" + LimitlessClient.slotKey(0) + "]", SukunaProgression.DISMANTLE, slash), 8, 96, 0xf0d5d5, true);
            g.drawString(mc.font, skillStatus("捌 [" + LimitlessClient.slotKey(1) + "]", SukunaProgression.CLEAVE, cleave), 8, 108, 0xff9292, true);
            g.drawString(mc.font, skillStatus("Shift+" + LimitlessClient.slotKey(2) + " 魔虚罗", SukunaProgression.MAHORAGA, summon), 8, 132, 0xc7b4e7, true);
            g.drawString(mc.font, WorldSlashClient.hud(mc.player.getUUID()), 8, 142, 0xffaaaa, true);
        }
    }

    private static Component skillStatus(String name, SukunaProgression ability, int cooldown) {
        return Component.literal(name + " · ").append(ProgressionClient.locked(ability)
                ? ProgressionClient.fingerLock(ability) : Component.literal(ready(remaining(cooldown))));
    }

    private static Component name(TechniqueForm choice) {
        return switch (choice) {
            case SELF -> Component.translatable("form.unlimitedvoid.self");
            case GOJO -> Component.translatable("form.unlimitedvoid.gojo");
            case SUKUNA -> Component.translatable("form.unlimitedvoid.sukuna");
        };
    }

    static final class FormScreen extends Screen {
        FormScreen() { super(Component.translatable("screen.unlimitedvoid.form")); }

        @Override
        protected void init() {
            int x = (width - 176) / 2;
            addRenderableWidget(Button.builder(numbered(1, TechniqueForm.GOJO), b -> choose(TechniqueForm.GOJO))
                    .bounds(x, height / 2 - 14, 176, 20).build());
            addRenderableWidget(Button.builder(numbered(2, TechniqueForm.SUKUNA), b -> choose(TechniqueForm.SUKUNA))
                    .bounds(x, height / 2 + 12, 176, 20).build());
        }

        private Component numbered(int number, TechniqueForm choice) {
            return Component.literal("[" + number + "] ").append(name(choice));
        }

        private void choose(TechniqueForm choice) {
            TechniqueLoadoutNetwork.select(choice);
            onClose();
        }

        @Override
        public boolean keyPressed(int key, int scan, int modifiers) {
            if (key == GLFW.GLFW_KEY_1 || key == GLFW.GLFW_KEY_2) {
                choose(key == GLFW.GLFW_KEY_1 ? TechniqueForm.GOJO : TechniqueForm.SUKUNA);
                return true;
            }
            if (SWITCH.matches(key, scan)) {
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics);
            graphics.drawCenteredString(font, title, width / 2, height / 2 - 39, 0xffffff);
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }

    @Mod.EventBusSubscriber(modid = UnlimitedVoid.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class TechniqueLoadoutClientRegistration {
        @SubscribeEvent
        public static void registerTechniqueLoadoutClientKeys(RegisterKeyMappingsEvent event) {
            event.register(SWITCH);
        }
    }
}
