package com.narutie.client;

import com.narutie.Eye;
import com.narutie.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Меню смены глаз (Shift + G). */
public class EyeMenuScreen extends Screen {
    private float spin;

    public EyeMenuScreen() {
        super(Component.literal("Выбор глаз"));
    }

    /** Расстояние между глазами подстраивается под ширину экрана. */
    private int spacing() {
        return Math.min(90, (width - 8) / Eye.values().length);
    }

    private int size() {
        return Math.min(56, spacing() - 16);
    }

    private int centerX(Eye eye) {
        return width / 2 + Math.round((eye.ordinal() - (Eye.values().length - 1) / 2F) * spacing());
    }

    private boolean over(Eye eye, double x, double y) {
        double dx = x - centerX(eye), dy = y - height / 2.0;
        return dx * dx + dy * dy <= size() * size() / 4.0;
    }

    @Override
    public void tick() {
        spin += 4;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, "Выбери глаза", width / 2, height / 2 - size(), 0xFFFFFF);
        for (Eye eye : Eye.values()) {
            boolean unlocked = (ClientState.mask & eye.bit()) != 0;
            boolean hover = unlocked && over(eye, mouseX, mouseY);
            if (!unlocked) g.setColor(0.25F, 0.25F, 0.25F, 1F);
            Overlay.drawEye(g, eye, centerX(eye), height / 2, hover ? size() + 8 : size(),
                    hover ? spin + partial * 4 : 0);
            g.setColor(1F, 1F, 1F, 1F);
            String label = eye == Eye.DESTRUCTION ? "Разрушение" : eye == Eye.HAWK ? "Ястреб" : eye.title;
            String status = !unlocked ? "закрыт" : ClientState.on && ClientState.eye == eye ? "активен" : "";
            g.drawCenteredString(font, label, centerX(eye), height / 2 + size() / 2 + 10, eye.color);
            g.drawCenteredString(font, status, centerX(eye), height / 2 + size() / 2 + 21, 0xAAAAAA);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (Eye eye : Eye.values()) {
            if (button == 0 && (ClientState.mask & eye.bit()) != 0 && over(eye, x, y)) {
                Net.toServer(new Net.Select(eye.ordinal()));
                onClose();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
