package com.telequinesis.client.mag;

import com.telequinesis.client.PsiVisual;
import com.telequinesis.client.gore.Victims;
import com.telequinesis.fx.Body;
import com.telequinesis.fx.V3;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Una criatura del juego, para el metal que se le pega. */
record EntityBody(Entity e) implements Body {
    @Override
    public V3 feet(float pt) {
        if (e instanceof LivingEntity l) return Victims.center(l, pt).add(0, -e.getBbHeight() * 0.5, 0);
        return PsiVisual.v3(e.getPosition(pt));
    }

    @Override
    public double wide() {
        return e.getBbWidth();
    }

    @Override
    public double tall() {
        return e.getBbHeight();
    }

    @Override
    public float yaw(float pt) {
        return e instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(pt);
    }

    @Override
    public boolean here() {
        return e.isAlive() && !e.isRemoved();
    }
}
