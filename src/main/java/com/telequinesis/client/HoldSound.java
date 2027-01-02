package com.telequinesis.client;

import com.telequinesis.ModStuff;
import com.telequinesis.anim.Act;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Zumbido que dura mientras alguien trae algo agarrado; sube de tono con la tension. */
final class HoldSound extends AbstractTickableSoundInstance {
    private final ClientState.Playing[] of;
    private final Entity who;

    HoldSound(Entity who) {
        super(ModStuff.HOLD.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.who = who;
        this.of = new ClientState.Playing[1];
        looping = true; delay = 0; volume = .01f; pitch = .8f;
        x = who.getX(); y = who.getY(); z = who.getZ();
    }
    @Override public boolean canStartSilent() { return true; }
    @Override
    public void tick() {
        of[0] = ClientState.PLAYING.get(who.getId());
        double k = of[0] == null || who.isRemoved() ? 0 : ClientState.grip(of[0], 0);
        if (k <= 0) { volume -= .12f; if (volume <= 0) { ClientState.HUMS.remove(who.getId()); stop(); } return; }
        double strain = of[0].act == Act.RIP || of[0].act == Act.THROW ? Math.min(1, of[0].secs(0) / of[0].act.hitTime()) : 0;
        volume += (float) ((.38 + .35 * strain) * k - volume) * .3f;
        pitch += (float) (.85 + .55 * strain - pitch) * .25f;
        x = who.getX(); y = who.getY(); z = who.getZ();
    }
}
