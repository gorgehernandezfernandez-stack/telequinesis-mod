package com.telequinesis.fx;

import java.util.Random;

/** Lo que los efectos necesitan del mundo. */
public interface FxWorld {
    void add(Fx fx);

    Random random();

    /** Identificador del bloque del suelo cerca de ese punto, o -1 si no hay. */
    int groundMaterial(double x, double y, double z);

    /** Altura del suelo debajo de ese punto (o la misma y si no hay suelo cerca). */
    double groundY(double x, double y, double z);

    /** Color del polvo que levantaría el suelo ahí. */
    int groundColor(double x, double y, double z);

    /** Luz ambiental entre 0 y 1. */
    float light(double x, double y, double z);

    /** Cuartea los bloques alrededor de un punto. {@code force}: 0..1. */
    void crack(double x, double y, double z, double radius, float force);
}
