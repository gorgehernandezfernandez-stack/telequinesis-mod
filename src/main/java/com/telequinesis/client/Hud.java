package com.telequinesis.client;

import com.telequinesis.Telequinesis;
import com.telequinesis.client.gui.Draw2D;
import com.telequinesis.core.Ability;
import com.telequinesis.core.PsiData;
import com.telequinesis.entity.DebrisEntity;
import com.telequinesis.fx.Palette;
import com.telequinesis.net.S2CState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** Indicador de energía, habilidad elegida, datos de lo que se sostiene y fatiga mental. */
public class Hud implements IGuiOverlay {
    private static final ResourceLocation VIGNETTE = Telequinesis.id("textures/gui/vineta.png");
    private static final Smooth ENERGY = new Smooth(), SHOW = new Smooth(), PAIN = new Smooth(), HOLD = new Smooth();
    private static int painTicks;
    private static int age;

    static void exhausted(int entity) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && p.getId() == entity) painTicks = 90;
    }

    static void tick() {
        age++;
        PsiVisual v = Visuals.local();
        boolean on = v != null && v.active();
        SHOW.to(on ? 1f : 0f, 0.22f);
        ENERGY.to(v == null || v.state() == null ? 1f : v.state().energy() / PsiData.MAX_ENERGY, 0.35f);
        if (painTicks > 0) painTicks--;
        float low = on && v.state().energy() < 22f ? 0.45f * (1f - v.state().energy() / 22f) : 0f;
        PAIN.to(Math.max(painTicks > 0 ? 1f : 0f, low), 0.16f, 0.05f);
        HOLD.to(on && v.held() >= 0 ? 1f : 0f, 0.35f);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        PsiVisual v = Visuals.local();
        float show = SHOW.get(pt);
        if (v == null || v.state() == null || show <= 0.01f && PAIN.get(pt) <= 0.01f) return;
        Palette pal = v.palette();
        float t = age + pt;

        float pain = PAIN.get(pt);
        float beat = (float) Math.pow(Math.max(0, Math.sin(t * 0.34)), 6);
        if (pain > 0.01f) Draw2D.texture(g, VIGNETTE, 0, 0, width, height, 0, 0, 256, 256, 256, 256, 0x7A0418, pain * (0.55f + 0.40f * beat));
        float strain = v.strainAmount(pt) * v.holdAmount(pt);
        float tint = show * (0.10f + 0.34f * Math.max(strain * strain, v.crushAmount(pt) * 0.8f) + 0.16f * v.turboAmount(pt));
        Draw2D.texture(g, VIGNETTE, 0, 0, width, height, 0, 0, 256, 256, 256, 256, Palette.mix(pal.main, 0, 0.45f), tint);
        if (show <= 0.01f) return;

        emblem(g, mc.font, v, pal, pt, t, show, height);
        if (HOLD.get(pt) > 0.02f) target(g, mc, v, pal, HOLD.get(pt), width, height);
        else if (v.flying()) {
            String kmh = Math.round(FlightController.speed() * 72) + " km/h";
            g.drawString(mc.font, kmh, width / 2 - mc.font.width(kmh) / 2, height / 2 + 14, Draw2D.argb(0.75f, pal.core));
        }
    }

    /** Emblema de abajo a la izquierda: anillo de energía, ícono y espera. */
    private static void emblem(GuiGraphics g, Font font, PsiVisual v, Palette pal, float pt, float t, float show, int height) {
        S2CState s = v.state();
        float cx = 32 - (1f - show) * 60f, cy = height - 34;
        float e = Mth.clamp(ENERGY.get(pt), 0f, 1f);
        boolean tired = v.exhausted();
        int main = tired ? 0xB5203A : pal.main, alt = tired ? 0xFF6A5A : pal.alt;
        Draw2D.glow(g, (int) cx, (int) cy, 44, main, 0.42f);
        Draw2D.circle(g, cx, cy, 19f, Draw2D.argb(0.72f, 0x140B2B), Draw2D.argb(0.80f, 0x0A0517));
        double a0 = Math.PI * 0.75, span = Math.PI * 1.5;
        Draw2D.arc(g, cx, cy, 20.5f, 25f, a0, a0 + span, Draw2D.argb(0.65f, 0x0A0517), Draw2D.argb(0.65f, 0x1B1036));
        int bright = Palette.mix(alt, 0xFFFFFF, 0.35f + 0.15f * (float) Math.sin(t * 0.15));
        Draw2D.arc(g, cx, cy, 21f, 24.5f, a0, a0 + span * e, Draw2D.argb(1f, main), Draw2D.argb(1f, bright));
        for (int i = 1; i < 6; i++) {
            double a = a0 + span * i / 6;
            Draw2D.arc(g, cx, cy, 20.5f, 25f, a - 0.018, a + 0.018, 0xFF0A0517, 0xFF0A0517);
        }
        Ability a = Ability.ALL[Math.floorMod(s.selected(), Ability.WHEEL)];
        int cd = v.cooldown(a.ordinal());
        boolean ready = cd <= 0 && !tired && s.energy() >= a.cost;
        Draw2D.icon(g, a, (int) cx - 13, (int) cy - 13, 26, ready ? pal.core : 0x7A7390, show);
        if (cd > 0 && a.cooldown > 0) {
            float k = Mth.clamp((cd - pt) / a.cooldown, 0f, 1f);
            Draw2D.arc(g, cx, cy, 0f, 18.5f, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * k, Draw2D.argb(0.62f, 0x05020C), Draw2D.argb(0.62f, 0x05020C));
        }
        int x = (int) cx + 31, y = (int) cy - 9;
        Component name = tired ? Component.translatable("hud.telequinesis.tired") : Component.translatable(a.nameKey());
        g.drawString(font, name, x, y, Draw2D.argb(Math.max(0.05f, show), tired ? 0xFF8A7A : pal.core));
        g.drawString(font, Component.translatable("hud.telequinesis.keys", Keys.USE.getTranslatedKeyMessage(), Keys.WHEEL.getTranslatedKeyMessage()), x, y + 11, Draw2D.argb(Math.max(0.05f, 0.62f * show), 0xCFC4EE));
    }

    /** Junto a la mira: qué se está sosteniendo, cuánto pesa y a qué distancia. */
    private static void target(GuiGraphics g, Minecraft mc, PsiVisual v, Palette pal, float k, int width, int height) {
        if (mc.level == null || mc.player == null) return;
        Entity e = mc.level.getEntity(v.held());
        if (e == null) return;
        float cx = width / 2f, cy = height / 2f, r = 15f + (1f - k) * 12f;
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + Math.PI / 4;
            Draw2D.arc(g, cx, cy, r, r + 1.5f, a - 0.32, a + 0.32, Draw2D.argb(0.9f * k, pal.alt), Draw2D.argb(0.35f * k, pal.main));
        }
        Component name = e instanceof DebrisEntity d ? d.getState().getBlock().getName() : e.getDisplayName();
        float kg = v.state().mass();
        String mass = kg >= 1000 ? String.format(java.util.Locale.ROOT, "%.1f t", kg / 1000f) : kg >= 10 ? Math.round(kg) + " kg" : String.format(java.util.Locale.ROOT, "%.1f kg", kg);
        String line = mass + "  ·  " + Math.round(e.distanceTo(mc.player)) + " m";
        int x = (int) cx + 24, y = (int) cy - 9;
        g.drawString(mc.font, name, x, y, Draw2D.argb(Math.max(0.05f, k), pal.core));
        g.drawString(mc.font, line, x, y + 11, Draw2D.argb(Math.max(0.05f, 0.85f * k), pal.alt));
        // barra de esfuerzo
        int w = 58;
        g.fill(x, y + 22, x + w, y + 24, Draw2D.argb(0.55f * k, 0x0A0517));
        g.fill(x, y + 22, x + Math.round(w * v.strainAmount(1f)), y + 24, Draw2D.argb(k, Palette.mix(pal.main, 0xFF3A3A, Math.max(0f, v.strainAmount(1f) * 2f - 1f))));
    }
}
