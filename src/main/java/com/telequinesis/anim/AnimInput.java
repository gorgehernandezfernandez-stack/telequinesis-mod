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
    public float strain;         // 0..1 esfuerzo por el peso
    public Effort effort;        // qué está haciendo a la fuerza, o null
    public float effortAmount;   // 0..1 qué tanto entró en esa postura
    public float effortT;        // 0..1 avance
    public float effortTicks;    // ticks desde que empezó
    public float magnet;         // 0..1 en un apartado del magnetismo
    public float juggle;         // 0..1 con metal flotando entre las manos
    public float carry;          // 0..1 con algo grande listo para aventarse, en una mano
    public float carryBoth;      // 0..1 lo mismo, pero hacen falta las dos
    public float guard;          // 0..1 escudo puesto
    public float dome;           // 0..1 encerrado entre las láminas
    public float swing;          // 0..1 avance del brazo al picar, colocar o usar
    public ClipId clip;          // golpe, lanzamiento, etc.
    public float clipTime;
    public ClipId prevClip;
    public float prevClipTime;
    public float prevClipWeight;
}
