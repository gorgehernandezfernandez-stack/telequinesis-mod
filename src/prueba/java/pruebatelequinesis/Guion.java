package pruebatelequinesis;

import com.mojang.blaze3d.vertex.PoseStack;
import com.telequinesis.Config;
import com.telequinesis.ModRegistry;
import com.telequinesis.client.ClientFx;
import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.Visuals;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.mag.Magnets;
import com.telequinesis.core.PsiData;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

/** Lo que se prueba, en orden. */
final class Guion {
    private final Director d;
    final Medidor floor;

    Guion(Director d) throws ReflectiveOperationException {
        this.d = d;
        floor = new Medidor();
        d.each = floor::tick;
    }

    static boolean spotless() {
        int[] c = GoreEngine.counts();
        return c[0] == 0 && c[1] == 0 && c[2] == 0 && ClientFx.INSTANCE.crackCount() == 0 && Magnets.counts()[1] == 0 && Magnets.counts()[3] == 0;
    }

    /** Todo se tiene que ir solo, poco después de caer. */
    void tidy(String what) {
        d.until(what + ": el piso queda limpio", 200, Guion::spotless);
        d.shot(what + "-limpio");
        d.shots();
    }

    static PsiVisual me() {
        return Visuals.local();
    }

    /** Cuántas criaturas vivas quedan cerca. */
    int alive() {
        ServerPlayer p = d.serverPlayer();
        return p == null ? -1 : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(60), e -> !(e instanceof Player) && e.isAlive() && e.getTags().contains("prueba")).size();
    }

    void clean(float yaw, float pitch) {
        d.command("kill @e[type=!player]", "tp @p 0.5 -60 0.5 " + yaw + " " + pitch);
        d.look(yaw, pitch);
        d.pause(12);
        d.run("limpia", GoreEngine::clear);
    }

    void mob(String type, double x, double z, String extra) {
        d.command("summon " + type + " " + x + " -60 " + z + " {Tags:[\"prueba\"],PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f]" + extra + "}");
    }

    void grab() {
        d.tap(GLFW.GLFW_KEY_R);
        d.until("agarra", 30, () -> me().held() >= 0);
        d.pause(14);
    }

    void result(String what, int left) {
        d.until(what + ": murieron", 60, () -> alive() <= left);
        d.note("  pedazos / gotas / manchas", () -> java.util.Arrays.toString(GoreEngine.counts()));
        d.shots();
        d.pause(12);
        d.shot(what + "-despues");
        d.shots();
        tidy(what);
    }

    void escribir() {
        d.command("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
                "time set 3000", "weather clear", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0",
                "fill -8 -60 16 9 -53 16 stone_bricks", "fill -8 -60 17 -8 -53 24 stone_bricks", "setblock -4 -60 9 oak_fence", "fill 5 -60 10 7 -58 12 oak_planks", "setblock 6 -57 11 torch");
        d.look(0, 0);
        d.pause(30);

        // ---- apartado del inventario
        d.run("abre el inventario", () -> d.mc.setScreen(new InventoryScreen(d.mc.player)));
        d.pause(10);
        d.shot("01-inventario");
        d.pause(2);
        d.run("cierra", () -> d.mc.player.closeContainer());
        d.pause(4);
        d.tap(GLFW.GLFW_KEY_K);
        d.until("abre el apartado", 60, () -> d.mc.screen != null);
        d.pause(10);
        d.shot("02-apartado");
        d.pause(2);
        d.run("equipa el nucleo", () -> {
            d.mc.player.closeContainer();
            d.onServer(s -> PsiData.of(d.serverPlayer()).items.setStackInSlot(PsiData.SOCKET, new ItemStack(ModRegistry.CORE.get())));
        });
        d.pause(12);
        d.shot("03-aviso");
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende el poder", 60, () -> me() != null && me().active());
        d.pause(9);
        d.burst("04-encender", 8, 1);
        d.shots();
        d.pause(40);
        d.shot("05-cuadro");

        d.run("zoologico", this::zoo);

        // ---- caminar y correr con el poder encendido
        clean(0, 0);
        d.command("tp @p 0.5 -60 -9.5 0 0");
        d.cam(-4.2, -58.4, -6.2, 0.5, -59.0, -6.2);
        d.pause(20);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.burst("06-caminar", 8, 3);
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, false);
        d.command("tp @p 0.5 -60 -12.5 0 0");
        d.pause(8);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.pause(8);
        d.burst("07-correr", 8, 2);
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, false);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.eyes();
        d.pause(10);

        // ---- R y clic izquierdo, vistos por el jugador
        clean(0, 4);
        mob("vindicator", 0.5, 6.5, "");
        d.pause(8);
        grab();
        d.shot("10-agarrado");
        d.click(0);
        d.burst("11-abrir", 24, 2);
        result("11-abrir", 0);

        // ---- lo mismo, de lado
        clean(0, 4);
        mob("vindicator", 0.5, 6.5, "");
        d.cam(-4.4, -58.0, 4.4, 0.7, -58.7, 3.4);
        d.pause(8);
        grab();
        d.click(0);
        d.burst("12-abrir-lado", 26, 2);
        result("12-abrir-lado", 0);

        // ---- clic derecho: contra la pared
        clean(0, 0);
        mob("creeper", 0.5, 5.5, "");
        d.eyes();
        d.pause(8);
        grab();
        d.click(1);
        d.pause(4);
        d.burst("13-estrellar", 20, 1);
        d.until("13-estrellar: murio", 60, () -> alive() <= 0);
        d.shots();
        d.cam(-3.5, -57.5, 11, 0.5, -58.6, 16);
        d.pause(4);
        d.shot("13-estrellar-pared");
        d.shots();
        tidy("13-estrellar");

        // ---- clic derecho visto de lado
        clean(0, 0);
        mob("zombie", 0.5, 5.5, ",ArmorItems:[{},{},{},{id:\"leather_helmet\",Count:1b}]");
        d.cam(-5.4, -57.6, 5.5, 0.6, -58.7, 6.0);
        d.pause(8);
        grab();
        d.click(1);
        d.burst("13b-estrellar-lado", 26, 1);
        d.until("13b: murio", 60, () -> alive() <= 0);
        d.shots();

        // ---- Z: cabezas, dejando la tecla apretada
        clean(0, 2);
        mob("pillager", -1.5, 6.5, "");
        mob("pillager", 0.5, 7.5, "");
        mob("evoker", 2.7, 6.5, "");
        d.cam(-2.6, -57.8, 1.6, 0.6, -58.8, 7);
        d.pause(8);
        d.hold(GLFW.GLFW_KEY_Z, true);
        d.burst("14-cabeza", 30, 2);
        d.until("14-cabeza: murieron los tres", 160, () -> alive() <= 0);
        d.hold(GLFW.GLFW_KEY_Z, false);
        d.shots();
        d.pause(30);
        d.shot("14-cabeza-despues");
        d.shots();

        // ---- cabezas de formas raras: de una en una, de cerca
        for (String kind : new String[]{"villager", "witch", "wolf", "chicken", "horse", "cow", "zombified_piglin", "iron_golem"}) {
            clean(0, 12);
            mob(kind, 0.5, 4.2, "");
            d.cam(-2.6, -58.3, 2.6, 0.5, -59.0, 4.3);
            d.pause(8);
            d.tap(GLFW.GLFW_KEY_Z);
            d.pause(9);
            d.burst("14b-" + kind, 8, 1);
            d.until("14b-" + kind + ": murio", 60, () -> alive() <= 0);
            d.shots();
            d.pause(14);
        }

        // ---- X: triturar
        clean(0, 2);
        mob("iron_golem", 0.5, 6.5, "");
        d.eyes();
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_X);
        d.burst("15-triturar", 16, 2);
        result("15-triturar", 0);
        clean(0, 2);
        mob("pig", 0.5, 5.5, "");
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_X);
        d.burst("15-triturar-cerdo", 17, 2);
        result("15-triturar-cerdo", 0);

        // ---- C: azotar
        clean(0, 5);
        mob("husk", 0.5, 5.5, "");
        d.cam(-6.2, -57.2, 5.6, 0.4, -58.9, 1.8);
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_C);
        d.burst("16-azotar", 26, 2);
        result("16-azotar", 0);

        // ---- G: corazón
        clean(0, 0);
        mob("pillager", 0.5, 4.5, "");
        d.eyes();
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_G);
        d.burst("17-corazon", 20, 2);
        result("17-corazon", 0);

        // ---- B: onda
        clean(0, 5);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, r = 3.2 + (i % 3) * 2.2;
            mob(i % 2 == 0 ? "vindicator" : "sheep", 0.5 + Math.sin(a) * r, 0.5 + Math.cos(a) * r, "");
        }
        d.cam(-9, -54.5, -5, 0.5, -59, 1);
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_B);
        d.pause(4);
        d.burst("18-onda", 16, 1);
        d.shots();
        d.pause(20);
        d.shot("18-onda-despues");
        d.note("18-onda: quedan", this::alive);
        d.shots();
        tidy("18-onda");

        // ---- H: empalar
        clean(0, 5);
        mob("vindicator", -1.5, 6.5, "");
        mob("cow", 1.7, 7.5, "");
        mob("creeper", 0.2, 9.5, "");
        d.cam(-4.8, -57.4, 3.4, 0.4, -58.6, 7.8);
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_H);
        d.pause(5);
        d.burst("19-empalar", 16, 1);
        d.shots();
        d.pause(30);
        d.shot("19-empalar-despues");
        d.until("19-empalar: murieron", 90, () -> alive() <= 0);
        d.shots();
        tidy("19-empalar");

        // ---- N: rebanar
        clean(0, 0);
        mob("vindicator", -1.6, 5.5, "");
        mob("zombie", 0.5, 6.5, ",ArmorItems:[{},{},{},{id:\"iron_helmet\",Count:1b}]");
        mob("spider", 2.6, 5.5, "");
        d.cam(-3.6, -57.9, 2.6, 0.6, -58.9, 6);
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_N);
        d.burst("20-rebanar", 18, 1);
        d.shots();
        d.pause(30);
        d.shot("20-rebanar-despues");
        d.note("20-rebanar: quedan", this::alive);
        d.shots();
        tidy("20-rebanar");

        // ---- J: licuadora
        clean(0, 8);
        for (int i = 0; i < 6; i++) mob(i % 3 == 0 ? "vindicator" : i % 3 == 1 ? "pig" : "husk", -3 + i * 1.3, 9 + (i % 2) * 2.4, "");
        d.cam(-7, -56, 1, 0.5, -57.6, 10);
        d.pause(8);
        d.tap(GLFW.GLFW_KEY_J);
        d.pause(14);
        d.burst("21-licuadora", 16, 5);
        d.shots();
        d.pause(20);
        d.shot("21-licuadora-despues");
        d.note("21-licuadora: quedan", this::alive);
        d.shots();
        tidy("21-licuadora");

        // ---- doble salto en supervivencia
        clean(0, -5);
        d.command("gamemode survival", "effect give @p saturation 200 5 true");
        d.behind();
        d.pause(10);
        doubleJump();
        d.until("vuela con doble salto (supervivencia)", 30, () -> me().flying());
        d.burst("30-despegue", 10, 1);
        d.shots();
        d.pause(16);
        d.shot("31-suspendido");
        d.until("31-suspendido: se cierran las grietas", 60, Guion::spotless);
        doubleJump();
        d.until("deja de volar con doble salto", 30, () -> !me().flying());
        d.command("gamemode creative");
        d.pause(30);

        // ---- doble salto en creativo, turbo y atravesar
        clean(0, 0);
        d.pause(10);
        doubleJump();
        d.until("vuela con doble salto (creativo)", 30, () -> me().flying() && !d.mc.player.getAbilities().flying);
        d.pause(14);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.look(180, 6);
        d.pause(22);
        d.shot("32-crucero");
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.pause(4);
        d.burst("33-turbo", 10, 1);
        d.shots();
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.hold(GLFW.GLFW_KEY_W, false);
        d.note("velocidad", () -> d.mc.player.getDeltaMovement().length());
        d.pause(20);
        doubleJump();
        d.pause(30);

        // ---- vuelo visto con los ojos del jugador: no debe haber lineas
        clean(180, 0);
        d.eyes();
        d.pause(10);
        doubleJump();
        d.burst("37-despegue-ojos", 6, 1);
        d.until("vuela (con sus ojos)", 30, () -> me().flying());
        d.shots();
        d.pause(14);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.look(180, 3);
        d.pause(24);
        d.burst("38-crucero-ojos", 3, 3);
        d.shots();
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.pause(14);
        d.burst("39-turbo-ojos", 6, 2);
        d.shots();
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.hold(GLFW.GLFW_KEY_W, false);
        d.pause(20);
        doubleJump();
        d.pause(30);

        clean(180, 0);
        d.command("tp @p 0.5 -58.6 0.5 180 0");
        mob("vindicator", 0.5, -34.5, "");
        mob("cow", 0.2, -38.5, "");
        d.eyes();
        d.pause(6);
        doubleJump();
        d.until("vuela", 30, () -> me().flying());
        d.run("apunta al mob", () -> d.chase = true);
        d.pause(12);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.pause(16);
        d.burst("34-atravesar", 30, 1);
        d.shots();
        d.run("ya no apunta", () -> d.chase = false);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.hold(GLFW.GLFW_KEY_W, false);
        d.note("34-atravesar: quedan", this::alive);
        d.pause(20);
        doubleJump();
        d.pause(30);

        // ---- golpe
        clean(0, 0);
        mob("vindicator", 0.5, 3.3, "");
        d.cam(-3.4, -58.2, 1.2, 0.5, -58.8, 2.4);
        d.pause(8);
        d.click(0);
        d.burst("35-golpe", 12, 1);
        d.shots();
        d.pause(20);
        d.shot("35-golpe-despues");
        d.shots();
        // ---- sin sangre: no debe quedar nada
        clean(0, 2);
        d.run("apaga la sangre", () -> Config.BLOOD.set(false));
        mob("vindicator", 0.5, 5.5, "");
        d.eyes();
        d.pause(8);
        grab();
        d.click(0);
        d.until("36-sin-sangre: murio", 80, () -> alive() <= 0);
        d.burst("36-sin-sangre", 3, 3);
        d.shots();
        d.check("36-sin-sangre: nada en el suelo", () -> GoreEngine.counts()[0] == 0 && GoreEngine.counts()[1] == 0 && GoreEngine.counts()[2] == 0);
        d.run("prende la sangre", () -> Config.BLOOD.set(true));
        d.note("en el piso", floor::toString);
        d.check("nada dura mas de 2 segundos en el piso", () -> floor.topPiece > 0 && floor.topStain > 0 && floor.topPiece <= 41 && floor.topStain <= 41);
        d.note("fin: pedazos / gotas / manchas", () -> java.util.Arrays.toString(GoreEngine.counts()));
    }

    /** Revisa con todas las criaturas del juego que se reconozcan bien la cabeza y el torso. */
    private void zoo() {
        try {
            Class<?> anatomy = Class.forName("com.telequinesis.client.gore.Anatomy"), part = Class.forName("com.telequinesis.client.gore.Part");
            Method of = anatomy.getDeclaredMethod("of", LivingEntity.class, float.class, PoseStack.class);
            of.setAccessible(true);
            Field[] f = new Field[8];
            String[] names = {"group", "kind", "shell", "area", "cx", "cy", "cz", "sure"};
            for (int i = 0; i < 8; i++) {
                f[i] = part.getDeclaredField(names[i]);
                f[i].setAccessible(true);
            }
            for (EntityType<?> t : ForgeRegistries.ENTITY_TYPES.getValues()) {
                if (t == EntityType.PLAYER || !DefaultAttributes.hasSupplier(t)) continue;
                Entity e = t.create(d.mc.level);
                if (!(e instanceof LivingEntity l)) continue;
                l.setPos(d.mc.player.position());
                List<?> parts = (List<?>) of.invoke(null, l, 1f, new PoseStack());
                Set<Integer> groups = new TreeSet<>();
                float[][] sum = new float[4][4];
                float total = 0;
                boolean told = false;
                for (Object q : parts) {
                    told |= f[7].getBoolean(q);
                    groups.add(f[0].getInt(q));
                    if (f[2].getBoolean(q)) continue;
                    int k = f[1].getInt(q);
                    float a = f[3].getFloat(q);
                    total += a;
                    for (int i = 0; i < 3; i++) sum[k][i] += f[4 + i].getFloat(q) * a;
                    sum[k][3] += a;
                }
                String h = sum[2][3] <= 0 ? "SIN CABEZA" : String.format(Locale.ROOT, "cabeza y=%.2f z=%.2f %d%%", sum[2][1] / sum[2][3], sum[2][2] / sum[2][3], Math.round(sum[2][3] * 100 / total));
                String b = sum[1][3] <= 0 ? "sin torso" : String.format(Locale.ROOT, "torso y=%.2f z=%.2f %d%%", sum[1][1] / sum[1][3], sum[1][2] / sum[1][3], Math.round(sum[1][3] * 100 / total));
                d.log((parts.isEmpty() ? "MAL  " : "     ") + EntityType.getKey(t).getPath() + ": alto " + l.getBbHeight() + ", " + parts.size() + " cajas, " + groups.size() + " grupos, " + (told ? "[modelo] " : "[forma] ") + h + ", " + b);
            }
        } catch (Throwable t) {
            d.fail("zoologico", t);
        }
    }

    void doubleJump() {
        d.tap(GLFW.GLFW_KEY_SPACE);
        d.pause(2);
        d.tap(GLFW.GLFW_KEY_SPACE);
    }
}
