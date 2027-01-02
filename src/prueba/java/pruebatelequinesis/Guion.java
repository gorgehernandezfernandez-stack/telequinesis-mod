package pruebatelequinesis;

import com.telequinesis.anim.Act;
import com.telequinesis.client.ClientState;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Lo que se prueba, en orden. */
final class Guion {
    private final Director d;
    private long from;
    private double dist;
    private double far;

    Guion(Director d) { this.d = d; }

    private int id() { return d.mc.player.getId(); }
    private List<LivingEntity> mobs() {
        ServerPlayer p = d.serverPlayer();
        return p == null ? List.of() : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(60), e -> !(e instanceof Player) && e.isAlive() && e.getTags().contains("prueba"));
    }
    private double away() {
        List<LivingEntity> l = mobs();
        return l.isEmpty() ? -1 : l.get(0).getBoundingBox().getCenter().distanceTo(d.serverPlayer().getEyePosition());
    }
    private void clean() {
        d.run("limpia", () -> { });
        d.command("kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0");
        d.look(0, 0);
        d.pause(30);
    }
    private void mob(String type, double x, double z) {
        d.command("summon " + type + " " + x + " -60 " + z + " {Tags:[\"prueba\"],PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f]}");
    }
    private void grab(String name, int photos) {
        d.run(name, () -> from = System.nanoTime());
        d.hold(GLFW.GLFW_KEY_R, true);
        if (photos > 0) d.burst(name, photos, 2);
        d.until(name + ": lo agarra", 60, () -> ClientState.gripping(id()) > .5);
        d.note("  segundos hasta agarrar", () -> String.format("%.2f", (System.nanoTime() - from) / 1e9));
        d.hold(GLFW.GLFW_KEY_R, false);
        d.pause(25);
        d.shots();
    }
    private void side() { d.cam(-5.5, -58, 5.5, 0, -58.2, 2.8); }

    void escribir() {
        d.command("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
                "time set 6000", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0", "item replace entity @p weapon.mainhand with telequinesis:orbe");
        d.look(0, 0);
        d.pause(60);

        // ---- apagado no hace nada
        mob("husk", .5, 6.5);
        d.pause(10);
        d.tap(GLFW.GLFW_KEY_R);
        d.pause(15);
        d.check("apagado: la R no hace nada", () -> ClientState.acting(id()) == null && !ClientState.power);
        d.shot("01-apagado");
        d.shots();

        // ---- encender con el objeto
        d.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        d.until("el orbe enciende el poder", 20, () -> ClientState.power);
        d.pause(30);
        d.shot("02-barra");
        d.shots();

        // ---- rapido, lento, rapido
        side();
        d.pause(5);
        grab("03-agarre-rapido", 8);
        d.tap(GLFW.GLFW_KEY_R);
        d.pause(40);
        grab("04-agarre-lento", 12);
        d.tap(GLFW.GLFW_KEY_R);
        d.pause(40);
        grab("05-agarre-rapido", 0);

        // ---- rueda
        d.eyes();
        d.pause(25);
        d.shot("06-cerca");
        d.shots();
        d.note("distancia normal", () -> dist = away());
        d.wheel(6, 1);
        d.pause(40);
        d.note("distancia despues de 6 arriba", this::away);
        d.check("la rueda lo aleja", () -> away() > dist + 4);
        d.shot("07-lejos");
        d.shots();
        d.wheel(9, -1);
        d.pause(40);
        d.note("distancia despues de 9 abajo", this::away);
        d.check("la rueda lo acerca", () -> away() < dist - 1.5);
        d.check("no cambio de objeto en la mano", () -> d.mc.player.getInventory().selected == 0);
        d.behind();
        d.pause(5);
        d.shot("08-tercera");
        d.shots();
        d.wheel(3, 1);
        d.pause(20);

        // ---- aventar contra una pared
        d.command("fill -6 -60 17 7 -53 23 dirt", "fill -6 -58 17 7 -56 23 stone", "fill -2 -60 17 3 -60 17 obsidian");
        side();
        d.pause(5);
        d.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        d.burst("09-aventar", 14, 5);
        d.pause(42);
        d.cam(-6, -56.5, 9, .5, -58, 18);
        d.shots();
        d.pause(60);
        d.shot("10-crater");
        d.shots();
        d.note("bloques de aire en la pared", () -> {
            int n = 0;
            for (int x = -6; x <= 7; x++) for (int y = -60; y <= -53; y++) for (int z = 17; z <= 23; z++)
                if (d.serverPlayer().level().getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) n++;
            return n;
        });

        // ---- arrancar
        for (String type : new String[]{"husk", "villager", "cow"}) {
            clean();
            mob(type, .5, 6.5);
            d.pause(10);
            side();
            grab("11-" + type, 0);
            d.shot("11-" + type + "-agarrado");
            d.shots();
            d.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            d.pause(18);
            d.shot("12-" + type + "-tension");
            d.pause(24);
            d.cam(-2.6, -57.8, 2.8, .4, -58.6, 5.6);
            d.burst("13-" + type + "-arranca", 9, 4);
            d.until(type + ": murio", 40, () -> mobs().isEmpty());
            d.shots();
            d.pause(25);
            d.shot("14-" + type + "-despues");
            d.shots();
        }
        // ---- el warden no
        clean();
        mob("warden", .5, 6.5);
        d.pause(5);
        d.eyes();
        grab("15-warden", 0);
        d.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        d.pause(10);
        d.check("al warden no se le arranca", () -> ClientState.acting(id()) == Act.GRAB && !mobs().isEmpty());
        d.shot("15-warden");
        d.shots();

        // ---- onda
        clean();
        for (double[] p : new double[][]{{3.5, 3.5}, {-3, 4}, {4.5, -2}, {-4, -3}}) d.command("summon villager " + p[0] + " -60 " + p[1] + " {Tags:[\"prueba\"],Silent:1b,Attributes:[{Name:\"generic.movement_speed\",Base:0.0}]}");
        d.pause(10);
        d.cam(-3, -58.4, 6.5, .5, -58.8, .5);
        d.tap(GLFW.GLFW_KEY_B);
        d.burst("16-onda", 16, 5);
        d.pause(50);
        d.note("distancias justo antes de la onda", () -> mobs().stream().map(e -> String.format("%.1f", e.distanceTo(d.serverPlayer()))).toList());
        d.until("la onda mata a los aldeanos", 90, () -> mobs().isEmpty());
        d.shots();
        d.eyes();
        d.pause(45);
        d.shot("17-recarga");
        d.shots();
        d.tap(GLFW.GLFW_KEY_B);
        d.pause(8);
        d.check("la onda se esta recargando", () -> ClientState.acting(id()) != Act.WAVE);
        d.pause(90);
        clean();
        d.command("fill -6 -60 17 7 -53 23 air");
        mob("iron_golem", .5, 4.5);
        d.run("mide el empuje", () -> far = 0);
        d.cam(-9, -52, -9, .5, -60, 6);
        d.tap(GLFW.GLFW_KEY_B);
        d.burst("18-empuje", 12, 6);
        for (int i = 0; i < 90; i++) {
            d.pause(2);
            d.check0(() -> { for (LivingEntity e : mobs()) far = Math.max(far, e.position().distanceTo(new net.minecraft.world.phys.Vec3(.5, -60, 4.5))); });
        }
        d.note("empuje en bloques", () -> far);
        d.shots();

        // ---- la onda vista desde los ojos
        d.pause(60);
        clean();
        mob("villager", 1.5, 5.5);
        d.eyes();
        d.pause(20);
        d.tap(GLFW.GLFW_KEY_B);
        d.pause(20);
        d.burst("18b-onda-ojos", 12, 4);
        d.shots();

        // ---- primera persona
        d.pause(60);
        clean();
        mob("husk", .5, 6.5);
        d.eyes();
        grab("19-primera", 6);
        d.click(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        d.burst("20-primera-arranca", 14, 5);
        d.shots();

        // ---- inventario y apagar
        clean();
        d.run("inventario", () -> d.mc.setScreen(new CreativeModeInventoryScreen(d.mc.player, d.mc.player.connection.enabledFeatures(), false)));
        d.pause(10);
        d.shot("21-inventario");
        d.shots();
        d.run("pasa a la segunda hoja", () -> {
            for (var w : d.mc.screen.children()) if (w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(">")) { b.onPress(); break; }
        });
        d.pause(5);
        d.run("abre el apartado", () -> {
            CreativeModeInventoryScreen s = (CreativeModeInventoryScreen) d.mc.screen;
            s.mouseClicked(s.getGuiLeft() + 14, s.getGuiTop() - 14, 0);
            s.mouseReleased(s.getGuiLeft() + 14, s.getGuiTop() - 14, 0);
        });
        d.pause(5);
        d.shot("21-apartado");
        d.shots();
        d.note("apartado registrado", () -> com.telequinesis.ModStuff.TAB.get().getDisplayName().getString() + " / " + com.telequinesis.ModStuff.TAB.get().getDisplayItems());
        d.run("cierra", () -> d.mc.setScreen(null));
        d.pause(10);
        d.click(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        d.until("el orbe apaga el poder", 20, () -> !ClientState.power);
        d.pause(30);
        d.shot("22-apagado");
        d.shots();
        d.note("sonidos que sonaron", () -> d.heard);
    }
}
