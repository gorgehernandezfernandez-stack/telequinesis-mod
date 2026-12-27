package com.telequinesis.fx;

/** Alguien a quien el metal se le clava, lo encierra o lo sigue. */
public interface Body {
    V3 feet(float pt);

    double wide();

    double tall();

    /** Hacia dónde ve su cuerpo, en grados. */
    float yaw(float pt);

    /** false cuando ya no está. */
    boolean here();
}
