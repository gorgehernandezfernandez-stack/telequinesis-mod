package pruebatelequinesis;

import com.telequinesis.ModRegistry;
import com.telequinesis.client.Visuals;
import com.telequinesis.core.PsiData;
import net.minecraft.client.CameraType;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Lo que se prueba, en orden. */
final class Guion {
    private final Director d;

    Guion(Director d) {
        this.d = d;
    }

    void escribir() {
        d.command("gamerule doDaylightCycle false", "gamerule doMobSpawning false", "gamerule doWeatherCycle false", "gamerule sendCommandFeedback false",
                "time set 3000", "weather clear", "kill @e[type=!player]", "tp @p 0.5 -60 0.5 0 0");
        d.look(0, 0);
        d.pause(30);
        d.shot("00-mundo");
        d.tap(GLFW.GLFW_KEY_K);
        d.until("abre el apartado", 60, () -> d.mc.screen != null);
        d.pause(15);
        d.shot("01-apartado");
        d.pause(3);
        d.run("equipa el nucleo", () -> {
            d.mc.player.closeContainer();
            d.onServer(s -> PsiData.of(d.serverPlayer()).items.setStackInSlot(PsiData.SOCKET, new ItemStack(ModRegistry.CORE.get())));
        });
        d.pause(15);
        d.tap(GLFW.GLFW_KEY_V);
        d.until("enciende el poder", 60, () -> Visuals.local() != null && Visuals.local().active());
        d.burst("02-encender", 8, 3);
        d.shots();
        d.pause(40);
        d.shot("03-encendido");
        d.command("summon zombie 0.5 -60 6.5 {NoAI:0b,PersistenceRequired:1b}");
        d.pause(10);
        d.look(0, 5);
        d.run("agarra", () -> {
            try {
                d.mouse(1, true);
            } catch (Exception e) {
                d.fail("clic", e);
            }
        });
        d.until("agarro algo", 40, () -> Visuals.local().held() >= 0);
        d.pause(20);
        d.shot("04-agarrado");
        d.click(0);
        d.burst("05-lanzar", 8, 2);
        d.shots();
        d.run("tercera persona", () -> d.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        d.pause(10);
        d.shot("06-tercera");
        d.tap(GLFW.GLFW_KEY_G);
        d.until("vuela", 40, () -> Visuals.local().flying());
        d.pause(20);
        d.shot("07-volando");
    }
}
