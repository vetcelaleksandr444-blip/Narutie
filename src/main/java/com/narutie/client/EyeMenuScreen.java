package com.narutie.client;

import com.narutie.Eye;
import com.narutie.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Меню смены глаз (Shift + G). */
public class EyeMenuScreen extends Screen {
    private static final int SIZE = 80, GAP = 40;
    private float spin;

    public EyeMenuScreen() {
        super(Component.literal("Выбор глаз"));
    }

    private int centerX(Eye eye) {
        return width / 2 + (eye == Eye.TENSEIGAN ? -1 : 1) * (SIZE + GAP) / 2;
    }

    private boolean over(Eye eye, double x, double y) {
        double dx = x - centerX(eye), dy = y - height / 2.0;
        return dx * dx + dy * dy <= SIZE * SIZE / 4.0;
    }

    @Override
    public void tick() {
        spin += 4;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, "Выбери глаза", width / 2, height / 2 - SIZE, 0xFFFFFF);
        for (Eye eye : Eye.values()) {
            boolean hover = over(eye, mouseX, mouseY);
            Overlay.drawEye(g, eye, centerX(eye), height / 2, hover ? SIZE + 10 : SIZE,
                    hover ? spin + partial * 4 : 0);
            String label = eye.title + (ClientState.on && ClientState.eye == eye ? " (активен)" : "");
            g.drawCenteredString(font, label, centerX(eye), height / 2 + SIZE / 2 + 10, eye.color);
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        for (Eye eye : Eye.values()) {
            if (button == 0 && over(eye, x, y)) {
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
