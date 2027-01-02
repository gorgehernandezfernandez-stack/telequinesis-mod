package com.telequinesis.client;

import com.telequinesis.Config;
import com.telequinesis.Telequinesis;
import com.telequinesis.client.gore.ScreenBlood;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.client.gui.Draw2D;
import com.telequinesis.client.gui.PowerScreen;
import com.telequinesis.client.mag.Magnets;
import com.telequinesis.client.mag.Uproot;
import com.telequinesis.core.Ability;
import com.telequinesis.core.PsiData;
import com.telequinesis.core.Sect;
import com.telequinesis.entity.DebrisEntity;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** El cuadro transparente con los poderes y sus letras, y lo que se puede hacer con quien está agarrado. */
public class Hud implements IGuiOverlay {
    private static final ResourceLocation VIGNETTE = Telequinesis.id("textures/gui/vineta.png");
    private static final int ROW = 13, WIDTH = 118, HEAD = 17;
    /** Apartado que se está viendo y ticks desde que cambió: los renglones entran deslizándose. */
    private static Sect seen = Sect.TELE;
    private static int since = 100;
    /** Ticks desde que terminó lo último que hizo a la fuerza. */
    private static int sinceAct = 100;
    private static final Smooth ENERGY = new Smooth(), SHOW = new Smooth(), HOLD = new Smooth(), OFF = new Smooth(), LIFE = new Smooth();
    /** Destello de cada renglón al usarlo. */
    private static final Map<Ability, Integer> FLASH = new EnumMap<>(Ability.class);

    static void pressed(Ability a) {
        FLASH.put(a, 8);
    }

    static void tick() {
        PsiVisual v = Visuals.local();
        boolean on = v != null && v.active();
        SHOW.to(on ? 1f : 0f, 0.25f);
        OFF.to(v != null && v.hasPower() && !on ? 1f : 0f, 0.25f);
        ENERGY.to(v == null || v.state() == null ? 1f : v.state().energy() / PsiData.MAX_ENERGY, 0.35f);
        HOLD.to(on && !v.domed() && (v.held() >= 0 || v.armed() || Uproot.aiming()) ? 1f : 0f, 0.35f);
        Sect now = v == null ? Sect.TELE : v.sect();
        since = now == seen ? since + 1 : 0;
        seen = now;
        LIFE.to(Minecraft.getInstance().player == null ? 1f : Minecraft.getInstance().player.getHealth() / Minecraft.getInstance().player.getMaxHealth(), 0.35f);
        FLASH.replaceAll((k, t) -> Math.max(0, t - 1));
        sinceAct = Minecraft.getInstance().player != null && Victims.of(Minecraft.getInstance().player.getId()) != null ? 0 : sinceAct + 1;
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float pt, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ScreenBlood.render(g, pt, width, height);
        PsiVisual v = Visuals.local();
        if (mc.options.hideGui || v == null || v.state() == null) return;
        float show = SHOW.get(pt), off = OFF.get(pt);

        // mientras hace fuerza la vista se cierra y late en rojo
        float force = v.effortAmount(pt) * v.effortProgress(pt);
        if (force > 0.02f) {
            float beat = (float) Math.pow(Math.max(0, Math.sin(v.time(pt) * 0.55)), 4);
            Draw2D.texture(g, VIGNETTE, 0, 0, width, height, 0, 0, 256, 256, 256, 256, Config.BLOOD.get() ? 0x5A0A0A : 0x101418, force * (0.55f + 0.35f * beat));
        }
        if (show > 0.02f && Config.LIST.get() && !(mc.screen instanceof PowerScreen)) list(g, mc.font, v, pt, show, width, height);
        if (off > 0.02f && show < 0.3f && Config.LIST.get()) hint(g, mc.font, v, off, width, height);
        if (show <= 0.02f) return;
        if (HOLD.get(pt) > 0.02f) target(g, mc, v, pt, HOLD.get(pt), width, height);
    }

    // ------------------------------------------------------------------ la lista

    private static int rows(Sect sect) {
        return sect.size() + (sect == Sect.GOLEM ? 0 : 1);
    }

    /** Dónde queda el cuadro: orilla izquierda, arriba, y su escala. */
    private static float[] box(int width, int height) {
        // si la ventana es chica, el cuadro se encoge para no tapar la barra de abajo
        int tall = HEAD + ROW * (Sect.SLOTS + 1) + 4;
        float k = (float) Math.min(Config.LIST_SIZE.get(), (height - 46.0) / tall);
        return new float[]{Config.LIST_LEFT.get() ? 5 : width - 5 - WIDTH * k, Math.max(4, (height - tall * k) * 0.42f), k};
    }

    private static void list(GuiGraphics g, Font font, PsiVisual v, float pt, float show, int width, int height) {
        Sect sect = v.sect();
        int rows = rows(sect), h = HEAD + ROW * rows + 4;
        float[] box = box(width, height);
        float k = box[2], slide = (1f - show) * (WIDTH + 10) * k;
        boolean left = Config.LIST_LEFT.get();
        g.pose().pushPose();
        g.pose().translate(box[0] + (left ? -slide : slide), box[1], 0);
        g.pose().scale(k, k, 1f);
        Draw2D.glass(g, 0, 0, WIDTH, h, show);

        g.pose().pushPose();
        g.pose().translate(6, 4, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(font, Component.translatable(sect.nameKey()), 0, 0, Draw2D.argb(0.92f * show, 0xFFFFFF), false);
        // cuál apartado es y con qué letra se pasa al que sigue
        if (sect.metal()) {
            String next = Keys.text(Keys.NEXT);
            int w = Math.max(11, font.width(next) + 5), x = (int) ((WIDTH - 12) / 0.75f) - w;
            Draw2D.keycap(g, font, next, x, -2, 0.3f, show);
            for (int i = 0; i < 2; i++) {
                int px = x - 6 * (2 - i) - 1;
                g.fill(px, 2, px + 4, 6, Draw2D.argb((i == sect.ordinal() - Sect.MAG1.ordinal() ? 0.95f : 0.28f) * show, 0xFFFFFF));
            }
        }
        g.pose().popPose();
        // energía: una línea que se vacía
        float e = Mth.clamp(ENERGY.get(pt), 0f, 1f);
        boolean tired = v.exhausted();
        g.fill(6, 12, WIDTH - 6, 14, Draw2D.argb(0.16f * show, 0xFFFFFF));
        g.fill(6, 12, 6 + Math.round((WIDTH - 12) * e), 14, Draw2D.argb((tired ? 0.9f : 0.85f) * show, tired || e < 0.2f ? 0xE24A4A : 0xFFFFFF));

        for (int i = 0; i < rows; i++) {
            Ability a = i < sect.size() ? sect.slot(i) : Ability.FLIGHT;
            float in = Mth.clamp((since + pt - i * 0.7f) / 5f, 0f, 1f), s = show * in;
            g.pose().pushPose();
            g.pose().translate((1f - in) * (left ? -16 : 16), 0, 0);
            row(g, font, v, sect, a, HEAD + i * ROW, pt, s, tired);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    private static boolean using(PsiVisual v, Ability a) {
        return switch (a) {
            case GRAB -> v.held() >= 0;
            case FLIGHT -> v.flying();
            case BLADES -> v.ammo() > 0 || v.lance();
            case SHIELD -> v.shielded();
            case UPROOT -> Uproot.aiming() || v.clod();
            case STRIP -> v.held() >= 0;
            case METEOR -> v.meteor();
            case DOME -> v.domed();
            default -> false;
        };
    }

    private static void row(GuiGraphics g, Font font, PsiVisual v, Sect sect, Ability a, int y, float pt, float show, boolean tired) {
        int wait = v.cooldown(a.ordinal());
        boolean using = using(v, a);
        float flash = Math.max(0f, (FLASH.getOrDefault(a, 0) - pt) / 8f);
        boolean ready = wait <= 0 && !tired;
        float bright = using ? 1f : flash;
        if (using) g.fill(3, y, WIDTH - 3, y + ROW - 1, Draw2D.argb(0.16f * show, 0xFFFFFF));
        if (flash > 0f) g.fill(3, y, WIDTH - 3, y + ROW - 1, Draw2D.argb(0.34f * flash * show, 0xFFFFFF));
        if (wait > 0) {
            float t = 1f - Mth.clamp((wait - pt) / Math.max(1, a.cooldown), 0f, 1f);
            g.fill(3, y, 3 + Math.round((WIDTH - 6) * t), y + ROW - 1, Draw2D.argb(0.12f * show, 0xFFFFFF));
        }
        float dim = ready || using ? 1f : 0.45f;
        int kw = Draw2D.keycap(g, font, Keys.label(sect, a), 5, y + 1, bright, show * dim);
        boolean speed = a == Ability.FLIGHT && using, held = using && (a == Ability.GRAB || a == Ability.STRIP);
        // lo que se dice del lado derecho: velocidad, cuántas piezas quedan o cuánto falta
        String note = speed ? Math.round(FlightController.speed() * 72) + " km/h" : a == Ability.BLADES && v.ammo() > 0 ? String.valueOf(v.ammo()) : wait > 8 ? String.format(java.util.Locale.ROOT, "%.1f", wait / 20f) : "";
        int nw = note.isEmpty() ? 0 : font.width(note) + 3;
        if (!speed) text(g, font, Component.translatable(held ? "ability.telequinesis.soltar" : sect == Sect.GOLEM && a == Ability.CRUSH ? "ability.telequinesis.lata" : a.nameKey()).getString(), 5 + Math.max(kw, 14) + 4, y + 3, WIDTH - 14 - Math.max(kw, 14) - nw, Draw2D.argb((0.62f + 0.38f * Math.max(bright, 0.75f)) * dim * show, 0xFFFFFF));
        if (!note.isEmpty()) g.drawString(font, note, WIDTH - 6 - font.width(note), y + 3, Draw2D.argb(0.75f * show, 0xFFFFFF), false);
    }

    /** Escribe y, si no cabe, encoge la letra. */
    private static void text(GuiGraphics g, Font font, String s, int x, int y, int max, int color) {
        float k = Math.min(1f, max / (float) Math.max(1, font.width(s)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1f - k) * 4f, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, s, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Con todo apagado: con qué letra se enciende cada poder que trae equipado. */
    private static void hint(GuiGraphics g, Font font, PsiVisual v, float show, int width, int height) {
        int y = (int) ((height - 17) * 0.42f);
        if (v.hasMind()) {
            hint(g, font, Keys.text(Keys.POWER), "power.telequinesis.mind", y, show, width);
            y += 19;
        }
        if (v.hasIron()) hint(g, font, Keys.text(Keys.NEXT), "power.telequinesis.iron", y, show, width);
    }

    private static void hint(GuiGraphics g, Font font, String key, String name, int y, float show, int width) {
        String s = Component.translatable(name).getString();
        int w = Math.max(11, font.width(key) + 5) + font.width(s) + 14, x = Config.LIST_LEFT.get() ? 5 : width - 5 - w;
        Draw2D.glass(g, x, y, w, 17, show * 0.8f);
        int kw = Draw2D.keycap(g, font, key, x + 4, y + 3, 0.4f, show);
        g.drawString(font, s, x + kw + 9, y + 5, Draw2D.argb(0.85f * show, 0xFFFFFF), false);
    }

    // ------------------------------------------------------------------ con alguien agarrado

    private static void target(GuiGraphics g, Minecraft mc, PsiVisual v, float pt, float show, int width, int height) {
        Font font = mc.font;
        int cx = width / 2, cy = height / 2;
        Victims.Act act = Victims.of(mc.player.getId());
        float force = act != null ? 1f : v.effortAmount(pt), p = act != null ? act.progress(pt) : v.effortProgress(pt);
        if (force > 0.03f) {
            // anillo de esfuerzo alrededor de la mira
            double a = -Math.PI / 2;
            Draw2D.arc(g, cx, cy, 11.5f, 14f, 0, Math.PI * 2, Draw2D.argb(0.30f * force, 0), Draw2D.argb(0.30f * force, 0));
            int c = com.telequinesis.fx.Palette.mix(0xFFFFFF, 0xE03030, p);
            Draw2D.arc(g, cx, cy, 11.5f, 14f, a, a + Math.PI * 2 * p, Draw2D.argb(0.95f * force, c), Draw2D.argb(0.95f * force, c));
            return;
        }
        if (sinceAct < 12) return;
        String l, r = null, extra = null;
        if (v.held() >= 0) {
            Entity e = mc.level == null ? null : mc.level.getEntity(v.held());
            if (e instanceof DebrisEntity d && d.isBall()) {
                l = "ability.telequinesis.aventar";
            } else {
                boolean block = e instanceof DebrisEntity;
                l = block ? "ability.telequinesis.pulverizar" : v.strips() ? "ability.telequinesis.quitar" : Ability.TEAR.nameKey();
                r = block ? "ability.telequinesis.aventar" : Ability.HURL.nameKey();
            }
        } else if (Uproot.aiming()) {
            l = "ability.telequinesis.arrancar";
            r = "ability.telequinesis.cancelar";
            extra = Component.translatable("hud.telequinesis.size", Keys.label(Sect.MAG2, Ability.UPROOT), String.format(java.util.Locale.ROOT, "%.0f", Uproot.radius() * 2 + 1)).getString();
        } else if (v.clod()) {
            l = "ability.telequinesis.aventar";
        } else if (v.meteor()) {
            // no se usa con clic: se suelta la letra
            label(g, font, v, Component.translatable("hud.telequinesis.meteor", String.format(java.util.Locale.ROOT, "%.0f", Magnets.meteorWidth(mc.player.getId())), Keys.label(Sect.MAG1, Ability.METEOR)).getString(), cx, cy + 20, show, width, height);
            return;
        } else if (v.lance()) {
            l = "ability.telequinesis.pico";
        } else if (v.ammo() > 0) {
            l = "ability.telequinesis.tirar";
            r = Ability.GATHER.nameKey();
        } else {
            return;
        }
        int y = cy + 20, wl = font.width(Component.translatable(l)) + 20, wr = r == null ? 0 : font.width(Component.translatable(r)) + 20;
        // de lado a lado si caben; si taparían el cuadro, uno debajo del otro, y si hace falta se recorren
        int xl = r == null ? cx - wl / 2 : cx - 5 - wl, xr = cx + 5, yr = y;
        if (r != null && covers(v, Math.min(xl, xr), Math.max(xl + wl, xr + wr), y, y + 15, width, height) != 0) {
            xl = cx - wl / 2;
            xr = cx - wr / 2;
            yr = y + 17;
        }
        xl += covers(v, xl, xl + wl, y, y + 15, width, height);
        if (r != null) xr += covers(v, xr, xr + wr, yr, yr + 15, width, height);
        prompt(g, font, l, xl, y, false, show, FLASH.getOrDefault(Ability.TEAR, 0) / 8f);
        if (r != null) prompt(g, font, r, xr, yr, true, show, FLASH.getOrDefault(Ability.HURL, 0) / 8f);
        if (extra != null) label(g, font, v, extra, cx, cy - 36, show, width, height);
    }

    private static void label(GuiGraphics g, Font font, PsiVisual v, String text, int cx, int y, float show, int width, int height) {
        int w = font.width(text) + 12, x = cx - w / 2;
        x += covers(v, x, x + w, y, y + 14, width, height);
        Draw2D.glass(g, x, y, w, 14, show * 0.85f);
        g.drawString(font, text, x + 6, y + 3, Draw2D.argb(0.9f * show, 0xFFFFFF), false);
    }

    /** Cuánto habría que recorrer algo hacia un lado para que no quede encima del cuadro; 0 = no lo toca. */
    private static int covers(PsiVisual v, int x0, int x1, int y0, int y1, int width, int height) {
        if (!Config.LIST.get()) return 0;
        float[] b = box(width, height);
        float right = b[0] + WIDTH * b[2], bottom = b[1] + (HEAD + ROW * rows(v.sect()) + 4) * b[2];
        if (x1 + 3 <= b[0] || x0 - 3 >= right || y1 <= b[1] || y0 >= bottom) return 0;
        return Config.LIST_LEFT.get() ? (int) Math.ceil(right + 3 - x0) : (int) Math.floor(b[0] - 3 - x1);
    }

    private static void prompt(GuiGraphics g, Font font, String key, int x, int y, boolean right, float show, float flash) {
        String s = Component.translatable(key).getString();
        int w = font.width(s) + 20;
        Draw2D.glass(g, x, y, w, 15, show);
        if (flash > 0f) g.fill(x + 1, y + 1, x + w - 1, y + 14, Draw2D.argb(0.30f * flash * show, 0xFFFFFF));
        Draw2D.mouse(g, x + 4, y + 2, right, 0.6f, show);
        g.drawString(font, s, x + 16, y + 4, Draw2D.argb(0.95f * show, 0xFFFFFF), false);
    }

    // ------------------------------------------------------------------ vida

    /** Barra de vida para cuando hay demasiada para dibujarla con corazones. @return false si se quedan los corazones */
    static boolean health(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMaxHealth() <= 80f || !(mc.gui instanceof ForgeGui gui)) return false;
        if (mc.options.hideGui || !gui.shouldDrawSurvivalElements()) return true;
        float hp = mc.player.getHealth(), max = mc.player.getMaxHealth(), k = Mth.clamp(hp / max, 0f, 1f), slow = Mth.clamp(LIFE.get(mc.getFrameTime()), 0f, 1f);
        int w = 81, x = g.guiWidth() / 2 - 91, y = g.guiHeight() - gui.leftHeight;
        gui.leftHeight += 11;
        Draw2D.glass(g, x, y, w, 10, 1f);
        // lo que acaba de perder se queda un instante más claro
        if (slow > k) g.fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * slow), y + 9, 0x80FFFFFF);
        int full = Math.round((w - 2) * k);
        g.fillGradient(x + 1, y + 1, x + 1 + full, y + 9, 0xE0D8323A, 0xE08E1620);
        g.fill(x + 1, y + 1, x + 1 + full, y + 3, 0x40FFFFFF);
        String s = Mth.ceil(hp) + " / " + Math.round(max);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + 2.2f, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        g.drawString(mc.font, s, -mc.font.width(s) / 2, 0, 0xFFFFFFFF, true);
        g.pose().popPose();
        return true;
    }
}
