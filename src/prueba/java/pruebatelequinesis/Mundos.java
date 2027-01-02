package pruebatelequinesis;

import com.telequinesis.ModRegistry;
import com.telequinesis.core.PsiData;
import com.telequinesis.core.Sect;
import java.util.List;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Mundos hechos con una versión anterior del mod, y salirse a la mitad de un poder. */
final class Mundos {
    static final String NAME = "mundo_viejo";
    private final Director d;

    Mundos(Director d) {
        this.d = d;
    }

    private PsiData data() {
        return PsiData.of(d.serverPlayer());
    }

    private LivingEntity mob() {
        for (LivingEntity e : d.serverPlayer().level().getEntitiesOfClass(LivingEntity.class, d.serverPlayer().getBoundingBox().inflate(40), x -> !(x instanceof Player) && x.isAlive() && x.getTags().contains("prueba"))) return e;
        return null;
    }

    private void leave() {
        d.run("guarda y sale", () -> {
            d.lockLook = false;
            d.mc.level.disconnect();
            d.mc.clearLevel(new GenericDirtMessageScreen(Component.literal("guardando")));
            d.mc.setScreen(new TitleScreen());
        });
        d.pause(20);
    }

    private void enter(String what) {
        d.run("abre el mundo", () -> d.mc.createWorldOpenFlows().loadLevel(d.mc.screen, NAME));
        d.until(what, 600, () -> d.mc.level != null && d.mc.player != null && d.mc.screen == null && d.serverPlayer() != null);
        d.note("pantalla", () -> d.mc.screen == null ? "ninguna" : d.mc.screen.getClass().getSimpleName() + " / " + d.mc.screen.getTitle().getString());
        d.pause(30);
    }

    /** Corre con el .jar de la versión anterior. */
    void sembrar() {
        d.command("gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 3000", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0");
        d.look(0, 0);
        d.run("equipa el nucleo", () -> d.onServer(s -> {
            data().items.setStackInSlot(PsiData.SOCKET, new ItemStack(ModRegistry.CORE.get()));
            d.serverPlayer().getInventory().add(new ItemStack(ModRegistry.SHARD.get(), 3));
        }));
        d.pause(10);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("version anterior: enciende", 60, () -> data().active);
        d.command("summon telequinesis:singularidad 0.5 -58 12", "summon telequinesis:escombro 6.5 -58 6");
        d.pause(5);
        d.shot("90-version-anterior");
        d.shots();
        leave();
    }

    /** Corre con el .jar nuevo sobre ese mismo mundo. */
    void abrir() {
        enter("abre el mundo de la version anterior");
        // el tiempo largo que dejó guardado la versión anterior no debe seguir mandando
        d.check("2 segundos en el piso, aunque ya hubiera ajustes guardados", () -> com.telequinesis.Config.floorTicks() == 40);
        d.check("con la version nueva tiene 500 de vida", () -> d.mc.player.getMaxHealth() == 500f && d.mc.player.getHealth() == 500f);
        d.check("conserva el nucleo equipado", () -> data().items.getStackInSlot(PsiData.SOCKET).is(ModRegistry.CORE.get()));
        d.check("conserva los fragmentos", () -> d.serverPlayer().getInventory().countItem(ModRegistry.SHARD.get()) == 3);
        d.command("kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0", "summon zombie 0.5 -60 5.5 {Tags:[\"prueba\"],PersistenceRequired:1b,Silent:1b,IsBaby:0b,ArmorItems:[{},{},{},{id:\"iron_helmet\",Count:1b}]}");
        d.look(0, 4);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende", 60, () -> data().active);
        d.pause(10);
        d.tap(GLFW.GLFW_KEY_R);
        d.pause(16);
        d.shot("91-mundo-viejo");
        d.shots();
        // se sale con el mob agarrado
        leave();
        enter("vuelve a entrar");
        d.pause(30);
        d.check("el mob quedo suelto", () -> mob() instanceof Mob m && !m.isNoGravity() && !m.isNoAi() && m.onGround());
        d.check("el poder empieza apagado", () -> !data().active);
        d.command("effect give @e[tag=prueba] slowness 60 9", "tp @e[tag=prueba] 0.5 -60 5.5", "tp @p 0.5 -60 0.5 0 0");
        d.look(0, 4);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende otra vez", 60, () -> data().active);
        d.pause(10);
        d.tap(GLFW.GLFW_KEY_R);
        d.pause(16);
        d.click(0);
        d.until("lo abre", 80, () -> mob() == null);
        d.pause(4);
        d.shot("92-mundo-viejo-abierto");
        d.shots();
        // se sale volando y con restos en el suelo
        d.tap(GLFW.GLFW_KEY_SPACE);
        d.pause(2);
        d.tap(GLFW.GLFW_KEY_SPACE);
        d.pause(12);
        leave();
        enter("entra despues de salirse volando");
        d.shot("93-reentrar");
        d.shots();
        // se sale con una cuchilla recién clavada y otra todavía flotando: las dos eran bloques suyos
        d.command("clear @p", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 14", "setblock 0 -60 5 iron_block", "setblock 3 -60 5 gold_block");
        d.look(0, 14);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende para salirse", 60, () -> data().active);
        d.check("el nucleo de antes sigue y las ranuras nuevas existen", () -> data().has(false) && !data().has(true) && data().items.getSlots() == PsiData.SLOTS);
        d.run("equipa el magnetico", () -> d.onServer(s -> data().items.setStackInSlot(PsiData.METAL + PsiData.SOCKET, new ItemStack(ModRegistry.MAGNET_CORE.get()))));
        d.pause(6);
        d.tap(GLFW.GLFW_KEY_M);
        d.until("magnetismo", 30, () -> Guion.me().sect() == Sect.MAG1);
        d.pause(4);
        d.tap(GLFW.GLFW_KEY_M);
        d.until("segundo apartado", 30, () -> Guion.me().sect() == Sect.MAG2);
        d.tap(GLFW.GLFW_KEY_X);
        d.until("bloque de hierro a cuchilla", 40, () -> Guion.me().ammo() == 1);
        d.pause(8);
        d.click(0);
        d.until("aventada", 20, () -> Guion.me().ammo() == 0);
        d.look(-30, 14);
        d.pause(4);
        d.tap(GLFW.GLFW_KEY_X);
        d.until("bloque de oro a cuchilla", 40, () -> Guion.me().ammo() == 1);
        leave();
        enter("entra a ver si estan");
        d.look(0, 14);
        d.pause(10);
        d.note("inventario", () -> d.serverPlayer().getInventory().items.stream().filter(i -> !i.isEmpty()).toList().toString());
        d.note("en el piso", () -> floor().toString());
        d.check("no se perdio el oro que flotaba", () -> count(Items.GOLD_BLOCK) == 1);
        d.check("ni el hierro que estaba clavado", () -> count(Items.IRON_BLOCK) == 1);
    }

    private List<ItemStack> floor() {
        return d.serverPlayer().level().getEntitiesOfClass(ItemEntity.class, d.serverPlayer().getBoundingBox().inflate(90)).stream().map(ItemEntity::getItem).toList();
    }

    private int count(Item i) {
        return d.serverPlayer().getInventory().countItem(i) + floor().stream().filter(s -> s.is(i)).mapToInt(ItemStack::getCount).sum();
    }
}
