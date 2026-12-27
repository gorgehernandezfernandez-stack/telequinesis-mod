package com.telequinesis.anim;

/** Todo lo que el animador necesita saber del jugador en un cuadro, ya suavizado. */
public final class AnimInput {
    public float time;           // ticks, con fracción
    public float stride;         // fase del paso, radianes
    public float headYaw;        // grados, relativo al cuerpo
    public float headPitch;      // grados, positivo = mira hacia abajo
    public float power;          // 0..1 poder encendido
    public float walk;           // 0..1 caminando
    public float run;            // 0..1 corriendo
    public float floatIdle;      // 0..1 levitando quieto
    public float air;            // 0..1 en el aire sin volar
    public float vertical;       // velocidad vertical (bloques/tick)
    public float crouch;         // 0..1
    public float fly;            // 0..1 volando
    public float flyForward;     // -1..1
    public float flySide;        // -1..1 (derecha positivo)
    public float flyUp;          // -1..1
    public float turbo;          // 0..1
    public float bank;           // grados de alabeo
    public float hold;           // 0..1 sosteniendo algo
    public float crush;          // 0..1 comprimiendo
    public float strain;         // 0..1 esfuerzo por el peso
    public float shield;         // 0..1
    public float slamRise;       // 0..1
    public float slamDive;       // 0..1
    public float channel;        // 0..1 gravedad cero / singularidad activa
    public float swing;          // 0..1 avance del brazo al picar, colocar o usar
    public ClipId clip;          // golpe, lanzamiento, etc.
    public float clipTime;
    public ClipId prevClip;
    public float prevClipTime;
    public float prevClipWeight;
}
