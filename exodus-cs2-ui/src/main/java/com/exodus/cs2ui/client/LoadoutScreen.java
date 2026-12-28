package com.exodus.cs2ui.client;

import com.exodus.cs2ui.LoadoutManager;
import com.exodus.cs2ui.LoadoutMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.settings.KeyModifier;

import java.util.List;

public final class LoadoutScreen extends AbstractContainerScreen<LoadoutMenu> {
    private static final int C_BG_WIN = 0xFF080B0F;
    private static final int C_BG_PANEL = 0xFF0E1319;
    private static final int C_BG_SLOT = 0xFF141B23;
    private static final int C_BORDER = 0xFF1C2632;
    private static final int C_BORDER_STRONG = 0xFF2A394A;
    private static final int C_ACCENT = 0xFF22C55E;
    private static final int C_ACCENT_BRIGHT = 0xFF4ADE80;
    private static final int C_ACCENT_DARK = 0xFF11291B;
    private static final int C_WARN = 0xFFFACC15;
    private static final int C_WARN_DARK = 0xFF2A2410;
    private static final int C_TEXT = 0xFFF3F6F9;
    private static final int C_MUTED = 0xFF94A3B4;
    private static final int C_DIM = 0xFF667586;

    private int btnMenuX, btnMenuY, btnMenuW, btnMenuH;
    private int listeningKeyIdx = -1;
    private final int[] bindX = new int[4];
    private final int[] bindY = new int[4];
    private final int[] bindW = new int[4];
    private final int[] bindH = new int[4];

    public LoadoutScreen(LoadoutMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 176;
        this.imageHeight = 206;
    }

    private static KeyMapping keyForIndex(int idx) {
        return switch (idx) {
            case 0 -> ExodusCS2Client.KEY_DRAW_PRIMARY;
            case 1 -> ExodusCS2Client.KEY_DRAW_PISTOL;
            case 2 -> ExodusCS2Client.KEY_DRAW_KNIFE;
            case 3 -> ExodusCS2Client.KEY_HOLSTER;
            default -> null;
        };
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f));
    }

    private void applyBind(int idx, InputConstants.Key key) {
        KeyMapping km = keyForIndex(idx);
        if (km != null) {
            km.setKeyModifierAndCode(KeyModifier.NONE, key);
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
            playClick();
        }
        this.listeningKeyIdx = -1;
    }

    private void resetBind(int idx) {
        KeyMapping km = keyForIndex(idx);
        if (km != null) {
            km.setToDefault();
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
            playClick();
        }
        this.listeningKeyIdx = -1;
    }

    private boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawSlotBox(GuiGraphics g, int x, int y, int borderCol) {
        g.fill(x, y, x + 18, y + 18, C_BG_SLOT);
        drawBorder(g, x, y, 18, 18, borderCol);
    }

    private void drawBindPill(GuiGraphics g, int idx, int px, int py, int pw, int ph, String text, boolean active, int mx, int my) {
        this.bindX[idx] = px;
        this.bindY[idx] = py;
        this.bindW[idx] = pw;
        this.bindH[idx] = ph;
        boolean listening = this.listeningKeyIdx == idx;
        boolean hovered = isInside(mx, my, px, py, pw, ph);

        int bg = listening ? C_WARN_DARK : (hovered ? C_ACCENT_DARK : C_BG_SLOT);
        int border = listening ? C_WARN : (hovered ? C_ACCENT : (active ? C_ACCENT : C_BORDER));
        int textCol = listening ? C_WARN : (hovered || active ? C_ACCENT_BRIGHT : C_MUTED);

        g.fill(px, py, px + pw, py + ph, bg);
        drawBorder(g, px, py, pw, ph, border);
        int tw = this.font.width(text);
        g.drawString(this.font, text, px + (pw - tw) / 2, py + 1, textCol, false);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my) {
        int x = this.leftPos;
        int y = this.topPos;

        // Window backdrop
        g.fill(x, y, x + this.imageWidth, y + this.imageHeight, C_BG_WIN);
        drawBorder(g, x, y, this.imageWidth, this.imageHeight, C_BORDER_STRONG);
        g.fill(x + 1, y + 1, x + this.imageWidth - 1, y + 2, C_ACCENT);

        // Header strip
        g.fill(x + 1, y + 2, x + this.imageWidth - 1, y + 18, C_BG_PANEL);
        g.fill(x + 1, y + 18, x + this.imageWidth - 1, y + 19, C_BORDER);
        g.fill(x + 7, y + 8, x + 11, y + 12, C_ACCENT);
        g.drawString(this.font, "СНАРЯЖЕНИЕ", x + 15, y + 6, C_TEXT, false);

        // Compact [Меню] button
        String mLbl = "Меню";
        this.btnMenuW = this.font.width(mLbl) + 10;
        this.btnMenuH = 12;
        this.btnMenuX = x + this.imageWidth - this.btnMenuW - 6;
        this.btnMenuY = y + 4;
        boolean mHov = isInside(mx, my, this.btnMenuX, this.btnMenuY, this.btnMenuW, this.btnMenuH);
        g.fill(this.btnMenuX, this.btnMenuY, this.btnMenuX + this.btnMenuW, this.btnMenuY + this.btnMenuH,
                mHov ? C_ACCENT_DARK : C_BG_SLOT);
        drawBorder(g, this.btnMenuX, this.btnMenuY, this.btnMenuW, this.btnMenuH, mHov ? C_ACCENT : C_BORDER);
        g.drawString(this.font, mLbl, this.btnMenuX + 5, this.btnMenuY + 2, mHov ? C_ACCENT_BRIGHT : C_MUTED, false);

        // Tactical Weapon Slots Section (3 slots: Primary, Pistol, Knife)
        g.fill(x + 6, y + 22, x + this.imageWidth - 6, y + 59, C_BG_PANEL);
        drawBorder(g, x + 6, y + 22, this.imageWidth - 12, 37, C_BORDER);

        int[] wx = {28, 80, 132};
        String[] labels = {"AR", "ПИСТ.", "НОЖ"};
        Minecraft mc = Minecraft.getInstance();
        int activeSlot = mc.player != null
                ? LoadoutManager.getState(mc.player).getActiveSlot()
                : ClientCS2Cache.loadoutDrawnSlot;
        for (int i = 0; i < 3; i++) {
            boolean active = activeSlot == i;
            drawSlotBox(g, x + wx[i] - 1, y + 29, active ? C_ACCENT : C_BORDER_STRONG);
            if (active) {
                String tag = "В РУКАХ";
                g.pose().pushPose();
                g.pose().translate(x + wx[i] + 8, y + 23.0f, 0.0f);
                g.pose().scale(0.62f, 0.62f, 1.0f);
                int tw = this.font.width(tag);
                g.drawString(this.font, tag, -tw / 2, 0, C_ACCENT_BRIGHT, false);
                g.pose().popPose();
            }
            String keyTxt = this.listeningKeyIdx == i ? "..." : ExodusCS2Client.shortKey(keyForIndex(i));
            String caption = labels[i] + " [" + keyTxt + "]";
            int pw = Math.max(44, this.font.width(caption) + 6);
            int px = x + wx[i] + 8 - pw / 2;
            px = Math.max(x + 8, Math.min(x + this.imageWidth - 8 - pw, px));
            drawBindPill(g, i, px, y + 48, pw, 10, caption, active, mx, my);
        }

        // Ammo Box Section (18 slots = 2 x 9)
        g.fill(x + 6, y + 60, x + this.imageWidth - 6, y + 109, C_BG_PANEL);
        drawBorder(g, x + 6, y + 60, this.imageWidth - 12, 49, C_BORDER);
        g.drawString(this.font, "Ящик патронов • авто-[R]", x + 10, y + 62, C_MUTED, false);
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(g, x + 7 + col * 18, y + 69 + row * 18, C_BORDER);
            }
        }

        // Player Inventory & Hotbar
        g.drawString(this.font, "Инвентарь", x + 8, y + 113, C_MUTED, false);
        String hKey = this.listeningKeyIdx == 3 ? "..." : ExodusCS2Client.shortKey(ExodusCS2Client.KEY_HOLSTER);
        String hint = "Убрать: [" + hKey + "]";
        int hw = this.font.width(hint) + 6;
        drawBindPill(g, 3, x + this.imageWidth - hw - 7, y + 112, hw, 10, hint, false, mx, my);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(g, x + 7 + col * 18, y + 123 + row * 18, C_BORDER);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(g, x + 7 + col * 18, y + 181, C_BORDER_STRONG);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        // Labels drawn crisply in renderBg with custom Exodus palette
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        this.renderTooltip(g, mx, my);

        if (this.menu.getCarried().isEmpty()) {
            for (int i = 0; i < 4; i++) {
                if (isInside(mx, my, this.bindX[i], this.bindY[i], this.bindW[i], this.bindH[i])) {
                    if (this.listeningKeyIdx == i) {
                        g.renderComponentTooltip(this.font, List.of(
                                Component.literal("§eНажмите клавишу или кнопку мыши"),
                                Component.literal("§7ESC — отмена • Backspace — очистить")
                        ), mx, my);
                    } else {
                        g.renderComponentTooltip(this.font, List.of(
                                Component.literal("§aЛКМ §7— изменить бинд клавиши"),
                                Component.literal("§eПКМ §7— сбросить по умолчанию")
                        ), mx, my);
                    }
                    break;
                }
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.listeningKeyIdx >= 0) {
            if (keyCode == InputConstants.KEY_ESCAPE) {
                this.listeningKeyIdx = -1;
                playClick();
                return true;
            }
            if (keyCode == InputConstants.KEY_BACKSPACE || keyCode == InputConstants.KEY_DELETE) {
                applyBind(this.listeningKeyIdx, InputConstants.UNKNOWN);
                return true;
            }
            applyBind(this.listeningKeyIdx, InputConstants.getKey(keyCode, scanCode));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (this.listeningKeyIdx >= 0) {
            if (button >= 2) {
                applyBind(this.listeningKeyIdx, InputConstants.Type.MOUSE.getOrCreate(button));
                return true;
            }
            this.listeningKeyIdx = -1;
            playClick();
            return true;
        }

        for (int i = 0; i < 4; i++) {
            if (isInside(mx, my, this.bindX[i], this.bindY[i], this.bindW[i], this.bindH[i])) {
                if (button == 0) {
                    this.listeningKeyIdx = i;
                    playClick();
                    return true;
                } else if (button == 1) {
                    resetBind(i);
                    return true;
                }
            }
        }

        if (button == 0 && isInside(mx, my, this.btnMenuX, this.btnMenuY, this.btnMenuW, this.btnMenuH)) {
            Minecraft.getInstance().setScreen(new ExodusCS2Screen(0));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
