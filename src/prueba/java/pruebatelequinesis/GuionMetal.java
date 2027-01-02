package pruebatelequinesis;

import com.telequinesis.ModRegistry;
import com.telequinesis.client.gore.GoreEngine;
import com.telequinesis.client.mag.Magnets;
import com.telequinesis.client.mag.Uproot;
import com.telequinesis.client.gui.PowerScreen;
import com.telequinesis.core.Ability;
import com.telequinesis.menu.PowerMenu;
import com.telequinesis.core.PsiData;
import com.telequinesis.core.Sect;
import com.telequinesis.entity.ClodEntity;
import com.telequinesis.entity.DebrisEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Todo lo del magnetismo, poder por poder, con teclas y clics de verdad. */
final class GuionMetal {
    private static final int R = GLFW.GLFW_KEY_R, Z = GLFW.GLFW_KEY_Z, X = GLFW.GLFW_KEY_X, C = GLFW.GLFW_KEY_C, G = GLFW.GLFW_KEY_G, B = GLFW.GLFW_KEY_B, H = GLFW.GLFW_KEY_H, M = GLFW.GLFW_KEY_M;

    private final Director d;
    private final Guion g;

    GuionMetal(Director d) throws ReflectiveOperationException {
        this.d = d;
        g = new Guion(d);
    }

    private ServerPlayer sp() {
        return d.serverPlayer();
    }

    private static com.telequinesis.client.PsiVisual me() {
        return Guion.me();
    }

    private LivingEntity first() {
        for (LivingEntity e : sp().level().getEntitiesOfClass(LivingEntity.class, sp().getBoundingBox().inflate(60), x -> !(x instanceof Player) && x.isAlive() && x.getTags().contains("prueba"))) return e;
        return null;
    }

    private <T extends Entity> List<T> near(Class<T> c, double r) {
        return sp().level().getEntitiesOfClass(c, sp().getBoundingBox().inflate(r));
    }

    private BlockState block(int x, int y, int z) {
        return sp().level().getBlockState(new BlockPos(x, y, z));
    }

    /** Pasa de apartado hasta llegar al que se pide. */
    /** El apartado en el que se quiere estar: V y M no recuerdan, siempre empiezan por el primero. */
    private Sect want = Sect.TELE;

    private void sect(Sect s) {
        d.run("quiere " + s, () -> want = s);
        d.pause(1);
        // de la telequinesis se llega con M; para regresar a ella hay que apagar
        d.run("apaga si hace falta", () -> {
            if (s == Sect.TELE && me().active() && me().sect().metal()) d.press(GLFW.GLFW_KEY_V, true);
        });
        d.pause(2);
        d.run("suelta V", () -> d.press(GLFW.GLFW_KEY_V, false));
        d.pause(6);
        wake();
    }

    private void wake() {
        for (int i = 0; i < 2; i++) {
            d.run("tecla del poder", () -> {
                if (want.metal() && (!me().active() || me().sect() != want)) d.press(M, true);
                if (!want.metal() && !me().active()) d.press(GLFW.GLFW_KEY_V, true);
            });
            d.pause(2);
            d.run("la suelta", () -> {
                d.press(M, false);
                d.press(GLFW.GLFW_KEY_V, false);
            });
            d.pause(8);
        }
        d.until("encendido en el apartado que toca", 20, () -> me().active() && me().sect() == want);
    }

    /** Terreno parejo y vacío, con todo apagado menos el poder. */
    private void stage(float yaw, float pitch) {
        // apagar y prender: así no queda nada flotando de la escena anterior
        d.run("apaga", () -> d.press(GLFW.GLFW_KEY_V, true));
        d.pause(2);
        d.run("suelta V", () -> d.press(GLFW.GLFW_KEY_V, false));
        d.until("apagado", 20, () -> !me().active());
        d.pause(2);
        wake();
        d.command("clear @p", "kill @e[type=!player]", "fill -14 -64 -14 14 -61 14 dirt", "fill -14 -61 -14 14 -61 14 grass_block", "fill -14 -60 -14 14 -50 14 air",
                "fill -14 -64 14 14 -61 34 dirt", "fill -14 -61 14 14 -61 34 grass_block", "fill -14 -60 14 14 -50 34 air", "tp @p 0.5 -60 0.5 " + yaw + " " + pitch);
        d.look(yaw, pitch);
        d.pause(14);
        d.run("limpia", () -> {
            GoreEngine.clear();
            d.onServer(s -> PsiData.of(sp()).energy = 100f);
        });
        d.pause(2);
    }

    private void clear(String what) {
        d.until(what + ": no queda nada en el aire ni en el piso", 260, Guion::spotless);
    }

    void escribir() {
        d.command("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule naturalRegeneration true",
                "time set 3000", "weather clear", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0");
        d.look(0, 0);
        d.pause(20);
        d.run("equipa el nucleo", () -> d.onServer(s -> PsiData.of(sp()).items.setStackInSlot(PsiData.SOCKET, new ItemStack(ModRegistry.CORE.get()))));
        d.command("gamemode survival", "effect give @p saturation 9999 5 true");
        d.pause(20);
        d.check("vida de warden (500)", () -> d.mc.player.getMaxHealth() == 500f && d.mc.player.getHealth() == 500f && sp().getHealth() == 500f);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende el poder", 60, () -> me() != null && me().active());
        d.pause(40);
        d.shot("m00-mente-y-vida");
        d.shots();
        d.tap(M);
        d.pause(8);
        d.check("sin el nucleo magnetico M no hace nada", () -> me().active() && me().sect() == Sect.TELE);
        d.tap(GLFW.GLFW_KEY_K);
        d.until("abre la telequinesis", 60, () -> d.mc.screen instanceof PowerScreen && !menu().metal);
        hoja("m01-tele-poderes", 97 + 20, 10);
        hoja("m01-tele-golem", 97 + 76, 10);
        d.run("toca el iman", () -> toca(211 + 30, 10));
        d.until("abre el magnetismo", 60, () -> d.mc.screen instanceof PowerScreen && menu().metal);
        d.pause(6);
        d.check("ahi espera su nucleo", () -> menu().altarFull() && !menu().equipped());
        d.shot("m01-iman-sin-equipar");
        d.shots();
        d.run("shift + clic lo equipa", () -> d.mc.gameMode.handleInventoryMouseClick(d.mc.player.containerMenu.containerId, 0, 0, ClickType.QUICK_MOVE, d.mc.player));
        d.until("nucleo magnetico equipado", 40, () -> PsiData.of(sp()).has(true) && PsiData.of(sp()).has(false) && me().hasIron());
        hoja("m01-iman-1", 97 + 20, 10);
        hoja("m01-iman-2", 97 + 76, 10);
        d.run("cierra", () -> d.mc.player.closeContainer());
        d.pause(6);

        sect(Sect.MAG1);
        d.pause(4);
        d.shot("m02-cuadro-metal-1");
        d.shots();
        moves();
        blades();
        gather();
        rain();
        cage();
        meteor();
        wall();
        dome();
        bury();
        fly();
        fight();
        sect(Sect.MAG2);
        d.shot("m20-cuadro-metal-2");
        d.shots();
        strip();
        shield();
        forge();
        uproot();
        golem();
        portal();
        rest();
        d.note("en el piso", g.floor::toString);
        d.check("nada dura mas de 2 segundos en el piso", () -> g.floor.topPiece <= 41 && g.floor.topStain <= 41);
    }

    // ------------------------------------------------------------------ caminar, correr

    private void moves() {
        stage(0, 0);
        d.command("tp @p 0.5 -60 -9.5 0 0");
        d.cam(-3.6, -58.3, -6.0, 0.5, -59.0, -7.4);
        d.pause(26);
        d.burst("m03-de-pie", 3, 12);
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, true);
        d.burst("m04-caminar", 6, 3);
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, false);
        d.command("tp @p 0.5 -60 -12.5 0 0");
        d.pause(8);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.hold(GLFW.GLFW_KEY_W, true);
        d.pause(8);
        d.burst("m05-correr", 6, 2);
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, false);
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.eyes();
        d.pause(6);
    }

    // ------------------------------------------------------------------ cuchillas

    private void blades() {
        stage(0, 4);
        d.cam(-5.2, -56.8, 5.4, 0.5, -58.6, 0.8);
        d.tap(R);
        d.burst("m10-sacar", 10, 3);
        d.shots();
        d.until("salen 30 cuchillas", 60, () -> me().ammo() == 30 && Magnets.counts()[0] == 30);
        d.eyes();
        d.pause(24);
        d.shot("m10-flotando-ojos");
        d.shots();
        d.cam(-2.6, -58.0, 4.2, 0.5, -58.9, 0.6);
        d.burst("m10-una-mano", 4, 10);
        d.shots();
        d.eyes();
        d.pause(4);
        g.mob("vindicator", 0.5, 9.5, "");
        d.pause(6);
        d.click(0);
        d.pause(10);
        d.check("un clic avienta una", () -> me().ammo() == 29);
        d.check("no se mueve la vida del mundo: el mob recibio el golpe", () -> first() == null || first().getHealth() < first().getMaxHealth());
        d.shot("m10-una-clavada");
        d.shots();
        g.mob("husk", -3.5, 11.5, "");
        g.mob("pillager", 4.0, 10.5, "");
        g.mob("cow", 0.5, 13.5, "");
        d.pause(6);
        d.button(0, true);
        d.burst("m11-rafaga", 14, 2);
        d.until("m11: murieron todos", 80, () -> g.alive() <= 0);
        d.until("dejandolo apretado salen todas", 80, () -> me().ammo() == 0);
        d.button(0, false);
        d.shots();
        d.pause(6);
        d.shot("m11-rafaga-despues");
        d.shots();
        clear("m11");
        // vista de lado
        stage(0, 2);
        d.tap(R);
        d.until("otra vez 30", 90, () -> me().ammo() == 30);
        g.mob("vindicator", 0.5, 7.5, "");
        g.mob("vindicator", 2.6, 8.5, "");
        d.cam(-5.6, -57.4, 4.6, 0.8, -58.7, 4.6);
        d.pause(10);
        d.button(0, true);
        d.burst("m12-rafaga-lado", 12, 1);
        d.shots();
        d.pause(20);
        d.button(0, false);
        d.check("m12: murieron", () -> g.alive() <= 0);
        clear("m12");
    }

    private void gather() {
        stage(0, 2);
        d.tap(R);
        d.until("30 para juntar", 90, () -> me().ammo() == 30);
        d.cam(-4.6, -57.0, 5.0, 0.4, -58.0, 1.0);
        d.pause(10);
        d.click(1);
        d.burst("m13-juntar", 9, 3);
        d.until("se juntan en un pico", 60, () -> me().lance() && me().ammo() == 0);
        d.shots();
        d.eyes();
        d.pause(8);
        d.shot("m13-pico-ojos");
        d.shots();
        g.mob("ravager", 0.5, 12.5, ",NoAI:1b");
        g.mob("vindicator", 0.5, 15.5, ",NoAI:1b");
        d.pause(8);
        d.cam(-6.0, -56.6, 6.0, 0.5, -58.6, 8.0);
        d.pause(3);
        d.click(0);
        d.burst("m14-pico", 16, 1);
        d.until("m14: atraviesa a los dos", 60, () -> g.alive() <= 0);
        d.shots();
        d.pause(8);
        d.shot("m14-pico-despues");
        d.shots();
        clear("m14");
    }

    // ------------------------------------------------------------------ escudo

    private void shield() {
        stage(0, 0);
        d.eyes();
        d.command("difficulty hard");
        d.tap(Z);
        d.until("escudo puesto", 30, () -> me().shielded());
        float[] before = new float[1];
        d.run("vida antes", () -> before[0] = sp().getHealth());
        g.mob("zombie", 0.5, 6.5, "");
        g.mob("vindicator", 4.5, 4.5, "");
        g.mob("creeper", -4.5, 4.5, "");
        for (int i = 0; i < 5; i++) {
            d.command("summon arrow " + (i - 1.5) + " -58.4 9.5 {Motion:[0.0,0.05,-1.6]}", "summon small_fireball 0.5 -58.6 9.5 {power:[0.0,0.0,-0.12]}");
            d.pause(5);
        }
        d.shot("m15-escudo-ojos");
        d.shots();
        d.cam(-6.5, -56.4, -4.5, 0.5, -58.8, 1.5);
        d.pause(10);
        d.burst("m15-escudo", 4, 8);
        d.shots();
        d.pause(50);
        d.check("nadie entra al escudo", () -> near(LivingEntity.class, 12).stream().noneMatch(e -> !(e instanceof Player) && e.distanceTo(sp()) < 2.4));
        d.check("nada le hizo dano", () -> sp().getHealth() >= before[0]);
        d.note("  vida", () -> sp().getHealth());
        d.eyes();
        d.tap(Z);
        d.until("escudo fuera", 30, () -> !me().shielded());
        d.command("difficulty normal");
        d.pause(8);
    }

    // ------------------------------------------------------------------ lluvia

    private void rain() {
        stage(0, -12);
        for (int i = 0; i < 7; i++) {
            double a = i * 0.9, r = 4 + i * 1.5;
            g.mob(i % 2 == 0 ? "husk" : "pillager", 0.5 + Math.sin(a) * r, 0.5 + Math.cos(a) * r, ",NoAI:1b");
        }
        d.command("summon husk 0.5 -60 21.5 {Tags:[\"lejos\"],NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        d.pause(8);
        d.tap(X);
        d.pause(10);
        d.burst("m16-lluvia-ojos", 5, 7);
        d.shots();
        d.until("m16: mueren los que estan a 15", 80, () -> g.alive() <= 0);
        d.check("el que esta a 21 bloques sigue vivo", () -> near(LivingEntity.class, 40).stream().anyMatch(e -> e.getTags().contains("lejos") && e.isAlive()));
        d.pause(6);
        d.shot("m16-lluvia-despues");
        d.shots();
        clear("m16");
        stage(0, 0);
        for (int i = 0; i < 4; i++) g.mob("vindicator", -4 + i * 3, 6.5 + i % 2, ",NoAI:1b");
        d.cam(-15, -54, 15, 0.5, -54, 3);
        d.pause(6);
        d.run("espera", () -> d.onServer(s -> PsiData.of(sp()).cooldown[com.telequinesis.core.Ability.RAIN.ordinal()] = 0));
        d.pause(4);
        d.tap(X);
        d.pause(6);
        d.burst("m17-lluvia", 12, 5);
        d.until("m17: murieron", 100, () -> g.alive() <= 0);
        d.shots();
        clear("m17");
        d.eyes();
    }

    // ------------------------------------------------------------------ prision

    private void cage() {
        stage(0, 6);
        g.mob("zombie", 0.5, 6.5, "");
        d.pause(6);
        d.tap(C);
        d.until("jaula cerrada", 40, () -> Magnets.counts()[2] == 1);
        d.cam(-3.0, -57.8, 3.4, 0.5, -58.9, 6.5);
        d.burst("m18-prision", 6, 4);
        d.shots();
        Vec3[] at = new Vec3[1];
        d.run("donde esta", () -> at[0] = first().position());
        d.pause(60);
        d.check("no puede salir", () -> first() != null && first().position().distanceTo(at[0]) < 0.6);
        d.eyes();
        d.pause(4);
        d.shot("m18-prision-ojos");
        d.shots();
        d.tap(C);
        d.until("se abre", 40, () -> Magnets.counts()[2] == 0);
        d.pause(60);
        d.check("ya camina", () -> first() != null && first().position().distanceTo(at[0]) > 0.6);
    }

    // ------------------------------------------------------------------ hierro a cuchilla

    private void forge() {
        stage(0, 14);
        d.command("setblock 0 -60 5 iron_block");
        d.pause(6);
        d.tap(X);
        d.until("el bloque se vuelve cuchilla", 40, () -> me().ammo() == 1 && block(0, -60, 5).isAir());
        d.shot("m19-de-bloque");
        d.shots();
        d.command("summon item 0.5 -59.5 5.5 {Item:{id:\"minecraft:gold_ingot\",Count:3b},PickupDelay:200}");
        d.pause(12);
        d.tap(X);
        d.until("3 lingotes: 3 cuchillas", 40, () -> me().ammo() == 4);
        g.mob("vindicator", 0.5, 7.5, ",NoAI:1b,HandItems:[{id:\"iron_axe\",Count:1b},{}]");
        d.look(0, 6);
        d.pause(10);
        d.tap(X);
        d.until("le quita el hacha de la mano", 40, () -> me().ammo() == 5 && first().getMainHandItem().isEmpty());
        d.pause(14);
        d.shot("m19-con-hacha");
        d.shots();
        d.button(0, true);
        d.until("las avienta", 60, () -> me().ammo() == 0);
        d.button(0, false);
        d.until("caen otra vez como objetos", 160, () -> near(ItemEntity.class, 40).stream().mapToInt(i -> i.getItem().getCount()).sum() >= 5);
        d.note("  objetos", () -> near(ItemEntity.class, 40).stream().map(i -> i.getItem().toString()).toList().toString());
        d.look(0, 30);
        d.pause(4);
        d.tap(X);
        d.pause(12);
        d.check("en el pasto no hay metal", () -> me().ammo() <= 1);
        d.tap(R);
        d.pause(10);

        // una puerta es una sola pieza, aunque se le apunte a la mitad de arriba
        stage(0, 1);
        d.command("setblock 0 -60 5 iron_door[half=lower]", "setblock 0 -59 5 iron_door[half=upper]");
        d.pause(6);
        d.tap(X);
        d.until("puerta de hierro: una cuchilla", 40, () -> me().ammo() == 1 && block(0, -60, 5).isAir() && block(0, -59, 5).isAir());
        d.pause(8);
        d.check("y no suelta otra puerta", () -> near(ItemEntity.class, 40).isEmpty());
        off();
        d.until("al apagar vuelve a su inventario", 40, () -> has(Items.IRON_DOOR) == 1 && near(ItemEntity.class, 40).isEmpty());

        // aventar el pico y apagar el poder al mismo tiempo: los lingotes no se pierden
        stage(0, 14);
        d.command("summon item 0.5 -59.5 5.5 {Item:{id:\"minecraft:gold_ingot\",Count:4b},PickupDelay:200}");
        d.pause(12);
        d.tap(X);
        d.until("4 lingotes: 4 cuchillas", 40, () -> me().ammo() == 4);
        d.pause(8);
        d.click(1);
        d.until("un pico de oro", 60, () -> me().lance());
        d.pause(6);
        d.button(0, true);
        d.pause(2);
        d.hold(GLFW.GLFW_KEY_V, true);
        d.pause(2);
        d.hold(GLFW.GLFW_KEY_V, false);
        d.button(0, false);
        d.until("aventar y apagar a la vez", 30, () -> !me().active());
        d.pause(20);
        d.note("  lingotes", () -> has(Items.GOLD_INGOT) + " en la mano, " + near(ItemEntity.class, 60).size() + " en el piso");
        d.until("no se pierde ningun lingote", 160, () -> has(Items.GOLD_INGOT) + near(ItemEntity.class, 90).stream().mapToInt(i -> i.getItem().getCount()).sum() == 4);
        d.check("ni se queda nada flotando", () -> Magnets.counts()[0] == 0);
        wake();
    }

    private PowerMenu menu() {
        return (PowerMenu) d.mc.player.containerMenu;
    }

    private void toca(double x, double y) {
        d.mc.screen.mouseClicked(d.mc.getWindow().getGuiScaledWidth() / 2 - 128 + x, d.mc.getWindow().getGuiScaledHeight() / 2 - 116 + y, 0);
    }

    private void hoja(String foto, double x, double y) {
        d.run(foto, () -> toca(x, y));
        d.pause(3);
        d.shot(foto);
        d.shots();
    }

    private int has(Item i) {
        return sp().getInventory().countItem(i);
    }

    private void off() {
        d.tap(GLFW.GLFW_KEY_V);
        d.until("se apaga", 30, () -> !me().active());
        wake();
    }

    // ------------------------------------------------------------------ cruzar un portal a medio poder

    private void portal() {
        sect(Sect.MAG2);
        stage(0, 14);
        d.eyes();
        d.command("setblock 0 -60 5 iron_block");
        d.pause(6);
        d.tap(X);
        d.until("una cuchilla para el viaje", 40, () -> me().ammo() == 1);
        sect(Sect.MAG1);
        d.look(0, -20);
        d.pause(4);
        d.hold(Z, true);
        d.pause(30);
        d.command("execute in minecraft:the_nether run tp @p 0.5 129 0.5");
        d.until("cruza al Nether con el meteoro a medias", 1200, () -> d.mc.level != null && d.mc.level.dimension() == Level.NETHER && d.mc.player != null && d.mc.screen == null);
        d.hold(Z, false);
        d.pause(100);
        d.check("sigue vivo, con el poder prendido y sin meteoro", () -> sp().isAlive() && me() != null && me().active() && !me().meteor() && me().ammo() == 0);
        d.check("la cuchilla volvio a su inventario", () -> has(Items.IRON_BLOCK) == 1);
        d.run("sin espera", () -> d.onServer(s -> {
            PsiData.of(sp()).cooldown[Ability.METEOR.ordinal()] = 0;
            PsiData.of(sp()).energy = 100f;
        }));
        d.pause(4);
        d.hold(Z, true);
        d.until("alla tambien se forma", 160, () -> me().meteor());
        d.shot("m46-nether");
        d.shots();
        d.look(0, 30);
        d.pause(4);
        d.hold(Z, false);
        d.pause(60);
        d.shot("m46-nether-despues");
        d.shots();
        d.command("execute in minecraft:overworld run tp @p 0.5 -60 0.5 0 0");
        d.until("y regresa", 1200, () -> d.mc.level != null && d.mc.level.dimension() == Level.OVERWORLD && d.mc.player != null && d.mc.screen == null);
        d.pause(30);
        d.check("con sus 500 de vida", () -> d.mc.player.getMaxHealth() == 500f && sp().getHealth() > 400f);
    }

    // ------------------------------------------------------------------ pedazo de piso

    private void uproot() {
        stage(0, 34);
        d.eyes();
        d.tap(C);
        d.until("aparece la rueda", 20, Uproot::aiming);
        d.pause(10);
        d.shot("m21-rueda");
        d.shots();
        d.wheel(3, 1);
        d.pause(8);
        d.check("con la rueda del raton crece", () -> Uproot.radius() == 4.0);
        d.shot("m21-rueda-grande");
        d.shots();
        d.wheel(3, -1);
        d.tap(C);
        d.pause(8);
        d.check("y con la misma letra tambien", () -> Uproot.radius() == 3.5);
        d.cam(-6.4, -55.6, 7.2, 0.5, -58.8, 3.0);
        d.pause(4);
        d.click(0);
        d.burst("m22-arrancar", 10, 3);
        d.until("lo arranca", 60, () -> me().clod());
        d.check("queda el hoyo", () -> block(0, -61, 2).isAir());
        d.shots();
        d.look(0, 4);
        d.pause(12);
        d.eyes();
        d.pause(8);
        d.shot("m22-en-la-mano-ojos");
        d.shots();
        for (int i = 0; i < 4; i++) g.mob(i % 2 == 0 ? "vindicator" : "sheep", -2 + i * 1.5, 16.5 + i % 2, "");
        d.pause(6);
        d.cam(-8, -55, 6, 0.5, -58.6, 11);
        d.pause(3);
        d.click(1);
        d.burst("m23-aventar", 16, 2);
        d.until("m23: los aplasta", 90, () -> g.alive() <= 1);
        d.shots();
        d.pause(4);
        d.shot("m23-aventar-despues");
        d.shots();
        d.check("ya no hay pedazo", () -> near(ClodEntity.class, 60).isEmpty());
        clear("m23");
        d.eyes();
    }

    // ------------------------------------------------------------------ volar sobre metal

    private void fly() {
        stage(0, -4);
        d.behind();
        d.pause(6);
        g.doubleJump();
        d.until("vuela", 30, () -> me().flying());
        d.pause(22);
        d.cam(0, 0, 0, 0, 0, 0);
        d.behind();
        d.shot("m24-volar-quieto");
        d.shots();
        d.hold(GLFW.GLFW_KEY_W, true);
        d.pause(14);
        d.shot("m24-volar-avanza");
        d.shots();
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, true);
        d.pause(12);
        d.shot("m24-volar-turbo");
        d.shots();
        d.hold(GLFW.GLFW_KEY_LEFT_CONTROL, false);
        d.hold(GLFW.GLFW_KEY_W, false);
        d.pause(18);
        d.eyes();
        d.look(0, 62);
        d.pause(6);
        d.shot("m24-volar-pies-ojos");
        d.shots();
        g.doubleJump();
        d.until("deja de volar", 30, () -> !me().flying());
        d.pause(40);
    }

    // ------------------------------------------------------------------ armadura

    private void strip() {
        String iron = ",ArmorItems:[{id:\"iron_boots\",Count:1b},{id:\"iron_leggings\",Count:1b},{id:\"iron_chestplate\",Count:1b},{id:\"iron_helmet\",Count:1b}]";
        stage(0, 2);
        g.mob("zombie", 0.5, 6.5, iron);
        d.eyes();
        d.pause(8);
        d.tap(R);
        d.until("lo agarra por la armadura", 30, () -> me().held() >= 0 && me().strips());
        d.pause(12);
        d.shot("m25-agarrado-ojos");
        d.shots();
        d.cam(-3.6, -57.8, 2.6, 0.6, -58.6, 4.6);
        d.pause(3);
        d.click(0);
        d.burst("m25-armadura", 18, 3);
        d.until("se queda sin armadura", 90, () -> first() != null && first().getItemBySlot(EquipmentSlot.HEAD).isEmpty() && first().getItemBySlot(EquipmentSlot.CHEST).isEmpty() && first().getItemBySlot(EquipmentSlot.LEGS).isEmpty() && first().getItemBySlot(EquipmentSlot.FEET).isEmpty());
        d.shots();
        d.check("las cuatro piezas caen al piso (o las recoge)", () -> near(ItemEntity.class, 30).size() + sp().getInventory().items.stream().filter(i -> !i.isEmpty()).count() == 4);
        d.check("sigue agarrado", () -> me().held() >= 0);
        d.pause(8);
        d.click(0);
        d.until("m25: ya sin armadura lo abre", 90, () -> g.alive() <= 0);
        d.pause(4);
        g.mob("cow", 0.5, 6.5, "");
        d.eyes();
        d.pause(12);
        d.tap(R);
        d.pause(10);
        d.check("a uno sin armadura no lo agarra", () -> me().held() < 0);
        clear("m25");
    }

    // ------------------------------------------------------------------ meteoro

    private void meteor() {
        stage(0, -30);
        d.eyes();
        d.hold(Z, true);
        d.pause(20);
        d.burst("m26-meteoro-ojos", 4, 18);
        d.until("el meteoro queda listo", 140, () -> me().meteor());
        d.shots();
        d.look(0, 10);
        for (int i = 0; i < 6; i++) g.mob(i % 2 == 0 ? "vindicator" : "husk", -5 + i * 2, 21 + i % 3, ",NoAI:1b");
        d.cam(-17, -52, 4, 0.5, -53, 10);
        d.pause(8);
        d.shot("m27-meteoro-listo");
        d.shots();
        d.pause(110);
        d.shot("m27-meteoro-gigante");
        d.check("sigue creciendo mientras no suelte", () -> Magnets.meteorWidth(d.mc.player.getId()) > 12);
        d.note("  ancho", () -> Magnets.meteorWidth(d.mc.player.getId()));
        d.eyes();
        d.pause(4);
        d.shot("m27-meteoro-gigante-ojos");
        d.cam(-26, -46, 2, 0.5, -52, 16);
        d.pause(4);
        d.hold(Z, false);
        d.burst("m27-meteoro", 22, 4);
        d.until("m27: cae y revienta", 160, () -> g.alive() <= 0);
        d.shots();
        d.pause(4);
        d.burst("m27-impacto", 5, 6);
        d.shots();
        d.check("deja un crater", () -> {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(-9, -64, 8, 9, -61, 34)) if (sp().level().getBlockState(p).isAir()) n++;
            d.log("     bloques destruidos: " + n);
            return n > 400;
        });
        clear("m27");
        d.eyes();
    }

    // ------------------------------------------------------------------ muro

    private int plates() {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(-6, -62, -6, 6, -54, 8)) if (sp().level().getBlockState(p).is(ModRegistry.PLATE.get())) n++;
        return n;
    }

    private void wall() {
        stage(0, 0);
        d.cam(-5.5, -57.0, -1.5, 0.5, -58.6, 3.0);
        d.tap(B);
        d.pause(3);
        d.burst("m28-muro", 14, 1);
        d.until("muro de 5 por 4", 40, () -> plates() == 20);
        d.check("a dos bloques libres de el", () -> block(0, -60, 1).isAir() && block(0, -60, 2).isAir() && block(0, -60, 3).is(ModRegistry.PLATE.get()));
        d.shots();
        d.eyes();
        d.pause(4);
        d.shot("m28-muro-ojos");
        d.shots();
        d.command("summon arrow 0.5 -58.5 9.5 {Motion:[0.0,0.0,-1.8]}");
        d.pause(16);
        d.tap(B);
        d.until("lo baja", 60, () -> plates() == 0);
    }

    // ------------------------------------------------------------------ blindaje

    private void dome() {
        stage(0, 0);
        d.cam(-3.6, -57.6, 4.4, 0.5, -58.8, 0.5);
        float[] before = new float[1];
        d.hold(H, true);
        d.burst("m29-blindaje", 8, 2);
        d.until("laminas arriba", 30, () -> me().domed());
        d.shots();
        d.pause(10);
        d.run("vida antes", () -> before[0] = sp().getHealth());
        g.mob("zombie", 0.5, 4.5, "");
        d.command("summon creeper 2.0 -60 2.5 {ignited:1b,Fuse:10}", "summon arrow 0.5 -58.6 8.5 {Motion:[0.0,0.0,-1.8]}");
        d.pause(24);
        d.shot("m29-blindaje-explosion");
        d.shots();
        d.check("ni la explosion ni la flecha le hacen dano", () -> sp().getHealth() >= before[0]);
        d.eyes();
        d.hold(GLFW.GLFW_KEY_W, true);
        d.pause(10);
        d.shot("m29-blindaje-ojos");
        d.shots();
        d.check("adentro no camina", () -> sp().position().distanceTo(new Vec3(0.5, sp().getY(), 0.5)) < 0.8);
        d.hold(GLFW.GLFW_KEY_W, false);
        d.hold(H, false);
        d.until("se bajan al soltar", 30, () -> !me().domed());
        d.pause(20);
    }

    // ------------------------------------------------------------------ pelear a golpes

    private float off(LivingEntity e) {
        Vec3 to = e.position().add(0, e.getBbHeight() * 0.6, 0).subtract(d.mc.player.getEyePosition()).normalize();
        return (float) Math.toDegrees(Math.acos(Math.min(1, to.dot(d.mc.player.getLookAngle()))));
    }

    private void fight() {
        stage(0, 20);
        d.eyes();
        d.command("summon ravager 3.5 -60 4.5 {Tags:[\"prueba\"],NoAI:1b,Health:100f}");
        d.pause(10);
        d.run("suelta la camara", () -> d.loose = true);
        d.note("  grados antes", () -> off(first()));
        d.click(0);
        d.pause(10);
        d.check("un golpe y la mira se va con el", () -> off(first()) < 8);
        d.shot("m32-pelea");
        d.command("tp @e[tag=prueba] -3.5 -60 2.5");
        d.pause(2);
        d.button(0, true);
        d.pause(16);
        d.check("se mueve y la mira lo sigue", () -> first() == null || off(first()) < 10);
        d.shot("m32-pelea-2");
        d.shots();
        d.until("con el boton apretado lo golpea hasta matarlo", 160, () -> first() == null);
        d.button(0, false);
        d.pause(40);
        // si jala la vista hacia otro lado, se le suelta
        d.command("summon ravager 0.5 -60 4.5 {Tags:[\"prueba\"],NoAI:1b,Health:400f}");
        d.pause(8);
        d.click(0);
        d.pause(6);
        d.run("voltea a proposito", () -> d.mc.player.setYRot(d.mc.player.getYRot() + 120));
        d.pause(14);
        d.check("si volteas, te suelta", () -> off(first()) > 80);
        d.run("otra vez fija", () -> d.loose = false);
        d.command("kill @e[tag=prueba]");
        clear("m32");
        stage(0, 60);
        d.command("summon cow 2.5 -60 0.5 {Tags:[\"prueba\"],NoAI:1b}");
        d.pause(6);
        float[] y = new float[1];
        d.run("mira el piso", () -> {
            d.loose = true;
            y[0] = d.mc.player.getYRot();
        });
        d.click(0);
        d.pause(10);
        d.check("junto a una vaca no le mueve la mira", () -> Math.abs(d.mc.player.getYRot() - y[0]) < 0.5f);
        d.run("otra vez fija", () -> d.loose = false);
    }

    // ------------------------------------------------------------------ sepultar

    private void bury() {
        stage(0, 6);
        g.mob("husk", 0.5, 5.5, "");
        d.cam(-3.6, -57.6, 2.6, 0.5, -58.9, 5.5);
        d.pause(8);
        d.tap(G);
        d.burst("m30-sepultar", 20, 3);
        d.until("m30: se lo lleva", 90, () -> g.alive() <= 0);
        d.shots();
        clear("m30");
        d.eyes();
        d.command("summon warden 0.5 -60 7.5", "tag @e[type=warden] add prueba");
        d.pause(20);
        d.run("listo otra vez", () -> d.onServer(s -> PsiData.of(sp()).cooldown[com.telequinesis.core.Ability.BURY.ordinal()] = 0));
        d.pause(4);
        d.note("  warden antes", () -> first() == null ? "nadie" : first().getHealth() + " en " + first().position() + ", " + me().held());
        d.tap(G);
        d.pause(18);
        d.note("  warden a la mitad", () -> first() == null ? "nadie" : first().getHealth() + " en " + first().position() + ", " + me().held());
        d.shot("m31-warden");
        d.shots();
        d.pause(32);
        d.note("  warden despues", () -> first() == null ? "nadie" : first().getHealth() + " en " + first().position() + ", " + me().held());
        d.check("un warden aguanta, pero herido", () -> first() != null && first().getHealth() < first().getMaxHealth());
        d.until("y las laminas se abren", 60, () -> Magnets.counts()[3] == 0);
    }

    // ------------------------------------------------------------------ gólem

    private void golem() {
        for (int k = 0; k < 4; k++) {
            stage(0, 2);
            if (k == 0) sect(Sect.TELE);
            g.mob("iron_golem", 0.5, 7.5, "");
            d.eyes();
            d.pause(10);
            d.tap(R);
            d.until("agarra al golem y sale su apartado", 30, () -> me().held() >= 0 && me().sect() == Sect.GOLEM);
            d.pause(12);
            if (k == 0) {
                d.shot("m40-cuadro-golem");
                d.shots();
            }
            d.cam(-5.0, -57.2, 2.6, 0.6, -58.2, 5.0);
            d.pause(3);
            switch (k) {
                case 0 -> {
                    d.tap(X);
                    d.burst("m41-picos", 12, 3);
                    d.until("se vuelve 30 picos", 60, () -> me().ammo() == 30 && g.alive() <= 0);
                    d.shots();
                    g.mob("vindicator", 0.5, 10.5, "");
                    g.mob("vindicator", -2.5, 11.5, "");
                    d.eyes();
                    d.pause(20);
                    d.shot("m41-picos-ojos");
                    d.shots();
                    d.button(0, true);
                    d.until("m41: los mata con los picos", 90, () -> g.alive() <= 0);
                    d.until("m41: salen todos", 90, () -> me().ammo() == 0);
                    d.button(0, false);
                    d.shot("m41-picos-clavados");
                    d.shots();
                }
                case 1 -> {
                    d.tap(C);
                    d.burst("m42-bola", 12, 3);
                    d.until("se vuelve bola y la trae en la mano", 60, () -> g.alive() <= 0 && me().held() >= 0 && d.mc.level.getEntity(me().held()) instanceof DebrisEntity b && b.isBall());
                    d.shots();
                    g.mob("vindicator", 0.5, 12.5, "");
                    g.mob("cow", 0.5, 15.5, "");
                    d.eyes();
                    d.pause(10);
                    d.shot("m42-bola-ojos");
                    d.shots();
                    d.click(0);
                    d.burst("m42-bola-lanzada", 10, 2);
                    d.until("m42: aplasta a alguien", 90, () -> g.alive() <= 1);
                    d.shots();
                }
                case 2 -> {
                    d.tap(G);
                    d.burst("m43-piezas", 18, 3);
                    d.until("m43: queda en piezas", 90, () -> g.alive() <= 0);
                    d.shots();
                }
                default -> {
                    d.tap(Z);
                    d.burst("m44-lata", 12, 3);
                    d.until("m44: aplastado como lata", 90, () -> g.alive() <= 0);
                    d.shots();
                }
            }
            d.until("vuelve el apartado de antes", 40, () -> me().sect() == Sect.TELE || me().held() >= 0);
            clear("golem " + k);
            d.eyes();
        }
    }

    // ------------------------------------------------------------------ apagar, morir, volver

    private void rest() {
        sect(Sect.MAG1);
        stage(0, 0);
        d.tap(R);
        d.until("30 antes de apagar", 90, () -> me().ammo() == 30);
        sect(Sect.MAG2);
        d.tap(Z);
        d.until("escudo antes de apagar", 40, () -> me().shielded());
        d.tap(GLFW.GLFW_KEY_V);
        d.until("al apagar se cae todo", 30, () -> !me().active() && Magnets.counts()[0] == 0 && !me().shielded());
        d.pause(4);
        d.check("dos avisos: uno por poder", () -> me().hasMind() && me().hasIron());
        d.shot("m50-apagado");
        d.pause(40);
        d.shot("m50-avisos");
        d.shots();
        d.check("sin poder encendido sigue teniendo 500", () -> d.mc.player.getMaxHealth() == 500f);
        wake();
        d.command("clear @p", "setblock 0 -60 5 iron_block");
        d.look(0, 14);
        d.pause(6);
        d.tap(X);
        d.until("con una cuchilla de hierro flotando", 40, () -> me().ammo() == 1);
        d.run("trae 300 de vida", () -> d.onServer(s -> sp().setHealth(300f)));
        d.pause(4);
        d.run("sale del End como lo hace el juego", () -> d.onServer(s -> sp().connection.player = s.getPlayerList().respawn(sp(), true)));
        d.pause(20);
        d.note("  vida", () -> d.mc.player.getHealth() + " de " + d.mc.player.getMaxHealth());
        d.until("al volver del End conserva nucleo y vida", 60, () -> d.mc.player.getMaxHealth() == 500f && Math.abs(d.mc.player.getHealth() - 300f) < 25f && PsiData.of(sp()).hasPower());
        d.check("y la cuchilla que traia volvio a ser suya", () -> has(Items.IRON_BLOCK) == 1);
        d.command("kill @p");
        d.until("pantalla de muerte", 60, () -> d.mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen);
        d.run("revive", () -> d.mc.player.respawn());
        d.until("revive con la vida llena", 120, () -> d.mc.screen == null && d.mc.player != null && d.mc.player.isAlive() && d.mc.player.getMaxHealth() == 500f && d.mc.player.getHealth() == 500f);
        d.check("y conserva el nucleo", () -> PsiData.of(sp()).hasPower() && PsiData.of(sp()).sect == Sect.MAG2);
        d.run("se quita los nucleos", () -> d.onServer(s -> {
            PsiData.of(sp()).items.setStackInSlot(PsiData.SOCKET, ItemStack.EMPTY);
            PsiData.of(sp()).items.setStackInSlot(PsiData.METAL + PsiData.SOCKET, ItemStack.EMPTY);
        }));
        d.until("sin nucleo vuelve a tener 20", 40, () -> d.mc.player.getMaxHealth() == 20f && d.mc.player.getHealth() == 20f);
        d.shot("m51-normal");
        d.shots();
    }
}
