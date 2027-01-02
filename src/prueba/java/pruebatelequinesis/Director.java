package pruebatelequinesis;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/** Maneja el juego como si fuera una persona: teclas, clics y miradas; toma fotos y apunta resultados. */
public final class Director {
    final Minecraft mc = Minecraft.getInstance();
    private final File out = new File("prueba");
    private final Deque<Paso> steps = new ArrayDeque<>();
    private final ExecutorService disk = Executors.newSingleThreadExecutor();
    private final long born = System.currentTimeMillis();
    /** Algo que se revisa en cada tick, mientras corren los pasos. */
    Runnable each;

    /** completo: todos los poderes; sembrar y abrir: mundos de otra versión. */
    private final String mode = System.getProperty("prueba.modo", "completo");
    private boolean started, finished;
    private int ticks, frames;
    private long fpsFrom = System.currentTimeMillis();
    float lookYaw, lookPitch;
    boolean lockLook;
    /** Sigue con la mira al mob de prueba más cercano. */
    boolean chase;

    interface Paso {
        /** @return true cuando terminó. */
        boolean tick() throws Exception;
    }

    // fotos pendientes
    private String shotName;
    private int shotLeft, shotEvery, shotSkip, shotIndex;

    Director() {
        out.mkdirs();
        log("== inicio " + mode + " ==");
    }

    // ------------------------------------------------------------------ pasos

    void run(String what, Runnable r) {
        steps.add(() -> {
            log("-- " + what);
            r.run();
            return true;
        });
    }

    void pause(int n) {
        int[] left = {n};
        steps.add(() -> --left[0] <= 0);
    }

    void until(String what, int max, BooleanSupplier ok) {
        int[] left = {max};
        steps.add(() -> {
            if (ok.getAsBoolean()) {
                log("OK   " + what + " (" + (max - left[0]) + " ticks)");
                return true;
            }
            if (--left[0] <= 0) {
                log("MAL  " + what + " (no paso en " + max + " ticks)");
                shotNow("mal-" + what.replaceAll("[^a-zA-Z0-9]+", "_"));
                return true;
            }
            return false;
        });
    }

    void check(String what, BooleanSupplier ok) {
        steps.add(() -> {
            boolean good = ok.getAsBoolean();
            log((good ? "OK   " : "MAL  ") + what);
            return true;
        });
    }

    void check0(Runnable r) {
        steps.add(() -> {
            r.run();
            return true;
        });
    }

    void note(String what, java.util.function.Supplier<Object> v) {
        steps.add(() -> {
            log("     " + what + ": " + v.get());
            return true;
        });
    }

    /** Una foto. */
    void shot(String name) {
        burst(name, 1, 1);
    }

    /** Varias fotos seguidas, una cada {@code every} ticks; no detiene los pasos siguientes. */
    void burst(String name, int n, int every) {
        steps.add(() -> {
            if (shotLeft > 0) return false;
            shotName = name;
            shotLeft = n;
            shotEvery = Math.max(1, every);
            shotSkip = 0;
            shotIndex = 0;
            return true;
        });
    }

    void shots() {
        steps.add(() -> shotLeft <= 0);
    }

    private void shotNow(String name) {
        shotName = name;
        shotLeft = 1;
        shotEvery = 1;
        shotSkip = 0;
        shotIndex = 0;
    }

    // ------------------------------------------------------------------ manos

    void tap(int key) {
        steps.add(() -> {
            press(key, true);
            return true;
        });
        pause(2);
        steps.add(() -> {
            press(key, false);
            return true;
        });
    }

    void hold(int key, boolean down) {
        steps.add(() -> {
            press(key, down);
            return true;
        });
    }

    void press(int key, boolean down) {
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, GLFW.glfwGetKeyScancode(key), down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    void click(int button) {
        steps.add(() -> {
            mouse(button, true);
            return true;
        });
        pause(2);
        steps.add(() -> {
            mouse(button, false);
            return true;
        });
    }

    void mouse(int button, boolean down) throws Exception {
        method(MouseHandler.class, long.class, int.class, int.class, int.class).invoke(mc.mouseHandler, mc.getWindow().getWindow(), button, down ? GLFW.GLFW_PRESS : GLFW.GLFW_RELEASE, 0);
    }

    /** El único método de la clase con esos parámetros: en el juego ya instalado los nombres son otros. */
    private static Method method(Class<?> c, Class<?>... types) throws NoSuchMethodException {
        for (Method m : c.getDeclaredMethods()) {
            if (m.getReturnType() != void.class || java.lang.reflect.Modifier.isStatic(m.getModifiers()) || !java.util.Arrays.equals(m.getParameterTypes(), types)) continue;
            m.setAccessible(true);
            return m;
        }
        throw new NoSuchMethodException(c + java.util.Arrays.toString(types));
    }

    /** Una vuelta de la rueda del ratón. */
    void wheel(int times, double way) {
        run("rueda", () -> {
            for (int i = 0; i < times; i++) net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.InputEvent.MouseScrollingEvent(way, false, false, false, 0, 0));
        });
    }

    /** Aprieta o suelta un botón del ratón y ahí lo deja. */
    void button(int button, boolean down) {
        steps.add(() -> {
            mouse(button, down);
            return true;
        });
    }

    void look(float yaw, float pitch) {
        steps.add(() -> {
            aim(yaw, pitch);
            return true;
        });
    }

    void aim(float yaw, float pitch) {
        lookYaw = yaw;
        lookPitch = pitch;
        lockLook = true;
        applyLook();
    }

    void freeLook() {
        steps.add(() -> {
            lockLook = false;
            return true;
        });
    }

    private void applyLook() {
        if (mc.player == null || !lockLook) return;
        if (chase && mc.level != null) {
            Entity best = null;
            for (Entity e : mc.level.entitiesForRendering()) if (e instanceof LivingEntity l && e != mc.player && l.isAlive() && (best == null || e.distanceTo(mc.player) < best.distanceTo(mc.player))) best = e;
            if (best != null) {
                Vec3 v = best.position().add(0, best.getBbHeight() * 0.6, 0).subtract(mc.player.getEyePosition());
                lookYaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
                lookPitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
            }
        }
        mc.player.setYRot(lookYaw);
        mc.player.setXRot(lookPitch);
        mc.player.yRotO = lookYaw;
        mc.player.xRotO = lookPitch;
    }

    // ------------------------------------------------------------------ cámara de cine

    private double[] film;

    /** Filma desde un punto fijo del mundo, mirando a otro. */
    void cam(double x, double y, double z, double tx, double ty, double tz) {
        steps.add(() -> {
            film = new double[]{x, y, z, tx, ty, tz};
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            return true;
        });
    }

    void eyes() {
        steps.add(() -> {
            film = null;
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            return true;
        });
    }

    void behind() {
        steps.add(() -> {
            film = null;
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            return true;
        });
    }

    @SubscribeEvent
    public void camera(ViewportEvent.ComputeCameraAngles event) {
        if (film == null) return;
        try {
            method(Camera.class, Vec3.class).invoke(event.getCamera(), new Vec3(film[0], film[1], film[2]));
        } catch (ReflectiveOperationException e) {
            fail("camara", e);
            film = null;
            return;
        }
        double dx = film[3] - film[0], dy = film[4] - film[1], dz = film[5] - film[2];
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        // se conserva el temblor
        event.setYaw(yaw + (event.getYaw() - event.getCamera().getYRot()));
        event.setPitch(pitch + (event.getPitch() - event.getCamera().getXRot()));
    }

    // ------------------------------------------------------------------ servidor

    void command(String... lines) {
        steps.add(() -> {
            onServer(s -> {
                CommandSourceStack src = s.getPlayerList().getPlayers().get(0).createCommandSourceStack().withPermission(4).withSuppressedOutput();
                for (String l : lines) {
                    int r = s.getCommands().performPrefixedCommand(src, l);
                    if (r <= 0) log("     (comando sin efecto: " + l + ")");
                }
            });
            return true;
        });
        pause(2);
    }

    void onServer(Consumer<MinecraftServer> c) {
        MinecraftServer s = mc.getSingleplayerServer();
        if (s != null) s.execute(() -> {
            try {
                c.accept(s);
            } catch (Throwable t) {
                fail("servidor", t);
            }
        });
    }

    ServerPlayer serverPlayer() {
        MinecraftServer s = mc.getSingleplayerServer();
        return s == null || s.getPlayerList().getPlayers().isEmpty() ? null : s.getPlayerList().getPlayers().get(0);
    }

    // ------------------------------------------------------------------ ciclo

    final java.util.Map<String, Integer> heard = new java.util.TreeMap<>();

    @SubscribeEvent
    public void sound(net.minecraftforge.client.event.sound.PlaySoundEvent event) {
        if (event.getOriginalSound().getLocation().getNamespace().equals("telequinesis")) heard.merge(event.getName(), 1, Integer::sum);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START || finished) return;
        ticks++;
        mc.setWindowActive(true);
        if (System.currentTimeMillis() - born > 19 * 60 * 1000L) {
            log("MAL  se acabo el tiempo");
            finish();
            return;
        }
        if (!started) {
            if (mc.getOverlay() != null || mc.level != null || !(mc.screen instanceof TitleScreen) || ticks < 40) {
                if (ticks % 200 == 0) log("     esperando el menu: " + mc.screen + " / " + mc.getOverlay());
                return;
            }
            started = true;
            log("menu principal listo en " + (System.currentTimeMillis() - born) / 1000 + " s");
            if (!mode.equals("abrir")) {
                createWorld("prueba_" + mode);
                until("el mundo cargo", 2400, () -> mc.level != null && mc.player != null && mc.screen == null && serverPlayer() != null);
                pause(40);
            }
            try {
                new Guion(this).escribir();
            } catch (Throwable t) {
                fail("guion", t);
            }
            return;
        }
        applyLook();
        mc.getToasts().clear();
        if (each != null) each.run();
        for (int k = 0; k < 50; k++) {
            Paso s = steps.peek();
            if (s == null) {
                if (shotLeft <= 0) finish();
                return;
            }
            try {
                if (!s.tick()) return;
            } catch (Throwable t) {
                fail("paso", t);
            }
            steps.remove(s);
        }
    }

    private void createWorld(String name) {
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(7L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            applyLook();
            return;
        }
        frames++;
        long now = System.currentTimeMillis();
        if (now - fpsFrom > 20000) {
            log("     " + frames * 1000 / (now - fpsFrom) + " cuadros por segundo");
            fpsFrom = now;
            frames = 0;
        }
        if (shotLeft <= 0) return;
        if (ticks < shotSkip) return;
        shotSkip = ticks + shotEvery;
        String name = shotName + (shotIndex > 0 || shotLeft > 1 ? String.format("-%02d", shotIndex) : "");
        shotIndex++;
        shotLeft--;
        try {
            NativeImage img = Screenshot.takeScreenshot(mc.getMainRenderTarget());
            File f = new File(out, name + ".png");
            disk.execute(() -> {
                try {
                    img.writeToFile(f);
                } catch (Exception e) {
                    fail("foto " + name, e);
                } finally {
                    img.close();
                }
            });
        } catch (Throwable t) {
            fail("foto " + name, t);
        }
    }

    // ------------------------------------------------------------------ resultados

    synchronized void log(String s) {
        System.out.println("[PRUEBA] " + s);
        try {
            Files.writeString(new File(out, "resultado.txt").toPath(), s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    void fail(String where, Throwable t) {
        StringWriter w = new StringWriter();
        t.printStackTrace(new PrintWriter(w));
        log("MAL  error en " + where + ": " + w);
    }

    private void finish() {
        finished = true;
        log("== fin ==");
        disk.shutdown();
        Thread t = new Thread(() -> {
            try {
                disk.awaitTermination(120, TimeUnit.SECONDS);
                Thread.sleep(500);
            } catch (InterruptedException ignored) {
                // se cierra de todos modos
            }
            Runtime.getRuntime().halt(0);
        });
        t.start();
    }
}
