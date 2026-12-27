package com.telequinesis.client;

import java.util.function.ToDoubleFunction;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Sonido continuo pegado a un jugador; su volumen y tono siguen lo que está pasando. */
final class LoopSound extends AbstractTickableSoundInstance {
    private final AbstractClientPlayer player;
    private final PsiVisual visual;
    private final ToDoubleFunction<PsiVisual> level;
    private final float basePitch, pitchRange;

    LoopSound(SoundEvent event, AbstractClientPlayer player, PsiVisual visual, ToDoubleFunction<PsiVisual> level, float basePitch, float pitchRange) {
        super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.visual = visual;
        this.level = level;
        this.basePitch = basePitch;
        this.pitchRange = pitchRange;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.pitch = basePitch;
        this.x = player.getX();
        this.y = player.getY();
        this.z = player.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        float v = (float) level.applyAsDouble(visual);
        if (player.isRemoved() || v <= 0.005f && volume <= 0.02f) {
            stop();
            return;
        }
        x = player.getX();
        y = player.getY() + 1;
        z = player.getZ();
        volume += (Math.min(1f, v) - volume) * 0.35f;
        pitch = basePitch + pitchRange * Math.min(1f, v);
    }
}
