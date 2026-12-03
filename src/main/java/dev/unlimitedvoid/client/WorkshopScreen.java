package dev.unlimitedvoid.client;

import dev.unlimitedvoid.CursedToolWorkshop;
import dev.unlimitedvoid.CursedToolWorkshop.Action;
import dev.unlimitedvoid.CursedToolWorkshop.Blueprint;
import dev.unlimitedvoid.CursedToolWorkshop.Material;
import dev.unlimitedvoid.CursedToolWorkshop.Result;
import dev.unlimitedvoid.CursedToolWorkshop.Status;
import dev.unlimitedvoid.CursedToolWorkshop.View;
import dev.unlimitedvoid.network.MissionNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Locale;

public final class WorkshopScreen extends Screen {
    private static final String PREFIX = "workshop.unlimitedvoid.";
    private static final int PANEL_HEIGHT = 211;
    private final Screen previous;
    private Blueprint blueprint = Blueprint.CLOUD;
    private final EnumMap<Blueprint, Button> tabs = new EnumMap<>(Blueprint.class);
    private View view;
    private Button action;
    private Result lastResult = Result.NONE;
    private int feedbackTicks;
    private int refreshTicks;
    private boolean awaiting;
    private int left, top, panelWidth;

    WorkshopScreen(Screen previous) {
        super(Component.translatable("screen.unlimitedvoid.workshop"));
        this.previous = previous;
    }

    @Override protected void init() {
        panelWidth = Math.min(width - 24, 272);
        left = (width - panelWidth) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        int footer = top + PANEL_HEIGHT - 31;
        action = addRenderableWidget(Button.builder(text("unlock"), button -> {
            awaiting = true;
            updateAction();
            MissionNetwork.workshop(blueprint, researchPending() ? Action.UNLOCK : Action.FORGE);
        }).bounds(left + 14, footer, panelWidth - 104, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
                .bounds(left + panelWidth - 84, footer, 70, 20).build());
        int x = left + 14;
        int tabWidth = (panelWidth - 36) / Blueprint.values().length;
        for (Blueprint entry : Blueprint.values()) {
            String key = "tab." + entry.name().toLowerCase(Locale.ROOT);
            tabs.put(entry, addRenderableWidget(Button.builder(text(key), button -> select(entry))
                    .bounds(x, top + 27, tabWidth, 20).build()));
            x += tabWidth + 4;
        }
        updateAction();
        refresh();
    }

    private void select(Blueprint entry) {
        blueprint = entry;
        view = null;
        awaiting = false;
        feedbackTicks = 0;
        updateAction();
        refresh();
    }

    @Override public void tick() {
        if (feedbackTicks > 0) feedbackTicks--;
        if (--refreshTicks <= 0) refresh();
    }

    private void refresh() {
        MissionNetwork.workshop(blueprint, Action.STATUS);
        refreshTicks = 20;
    }

    public static void receive(View view) {
        if (!(Minecraft.getInstance().screen instanceof WorkshopScreen screen) || view.blueprint() != screen.blueprint) return;
        screen.view = view;
        screen.awaiting = false;
        if (view.result() != Result.NONE) {
            screen.lastResult = view.result();
            screen.feedbackTicks = 50;
        }
        screen.updateAction();
    }

    private void updateAction() {
        tabs.forEach((entry, tab) -> tab.active = entry != blueprint);
        action.setMessage(text(researchPending() ? "unlock" : "forge" + toolSuffix()));
        action.active = !awaiting && view != null
                && (view.status() == Status.READY_TO_UNLOCK || view.status() == Status.READY_TO_FORGE);
    }

    private String toolSuffix() {
        return blueprint == Blueprint.CLOUD ? "" : "_" + blueprint.name().toLowerCase(Locale.ROOT);
    }

    private boolean researchPending() {
        return blueprint == Blueprint.CLOUD && (view == null || switch (view.status()) {
            case NEED_MATERIALS, NEED_SPACE, READY_TO_FORGE -> false;
            default -> true;
        });
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left, top, left + panelWidth, top + PANEL_HEIGHT, 0xEF151322);
        graphics.fill(left, top, left + panelWidth, top + 2, 0xFFB196F2);
        graphics.drawString(font, title, left + 14, top + 12, 0xFFCAB4FC);
        var output = blueprint.tool.get().getDefaultInstance();
        graphics.renderItem(output, left + 13, top + 52);
        graphics.drawString(font, output.getHoverName(), left + 34, top + 56, 0xFFFFFFFF);
        String key = view == null ? "loading" : view.status().name().toLowerCase(Locale.ROOT);
        if (feedbackTicks > 0) key = lastResult.name().toLowerCase(Locale.ROOT);
        if (key.equals("ready_to_forge") || key.equals("forged") || key.equals("need_space")) {
            key += toolSuffix();
        }
        graphics.drawWordWrap(font, text(key), left + 14, top + 75, panelWidth - 28, 0xFFD1CBDC);
        int y = top + 102;
        if (researchPending()) {
            material(graphics, CursedToolWorkshop.RESEARCH, y);
            y += 18;
        }
        for (Material material : blueprint.materials) {
            material(graphics, material, y);
            y += 18;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void material(GuiGraphics graphics, Material material, int y) {
        var icon = material.item().getDefaultInstance();
        int owned = minecraft.player == null ? 0 : CursedToolWorkshop.count(minecraft.player.getInventory(), material.item());
        graphics.renderItem(icon, left + 14, y);
        graphics.drawString(font, icon.getHoverName(), left + 36, y + 4, 0xFFE8E2F2);
        String count = owned + " / " + material.amount();
        graphics.drawString(font, count, left + panelWidth - 14 - font.width(count), y + 4,
                owned >= material.amount() ? 0xFFB6E6C8 : 0xFFF0A6A1);
    }

    private static Component text(String key) { return Component.translatable(PREFIX + key); }

    @Override public void onClose() { minecraft.setScreen(previous); }

    @Override public boolean isPauseScreen() { return false; }
}
