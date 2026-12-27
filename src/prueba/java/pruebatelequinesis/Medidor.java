package pruebatelequinesis;

import com.telequinesis.client.gore.GoreEngine;
import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/** Cronometra cada pedazo y cada mancha desde que tocó el piso hasta que desapareció. */
final class Medidor {
    private final Map<Object, Integer> since = new IdentityHashMap<>();
    private final Field list, down, big, small;
    private final Class<?> piece;
    private int now, pieces, stains;
    /** Lo más que duró algo en el piso, en ticks (20 por segundo). */
    int topPiece, topStain;

    Medidor() throws ReflectiveOperationException {
        piece = Class.forName("com.telequinesis.client.gore.Piece");
        Class<?> s = Class.forName("com.telequinesis.client.gore.Stains");
        list = open(GoreEngine.class, "PIECES");
        down = open(piece, "down");
        big = open(s, "BIG");
        small = open(s, "SMALL");
    }

    private static Field open(Class<?> c, String name) throws ReflectiveOperationException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    void tick() {
        now++;
        Set<Object> live = Collections.newSetFromMap(new IdentityHashMap<>());
        try {
            for (Object q : (Collection<?>) list.get(null)) if (down.getBoolean(q)) live.add(q);
            live.addAll((Collection<?>) big.get(null));
            live.addAll((Collection<?>) small.get(null));
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        for (Object o : live) since.putIfAbsent(o, now);
        for (Iterator<Map.Entry<Object, Integer>> it = since.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Object, Integer> e = it.next();
            Object o = e.getKey();
            if (live.contains(o)) continue;
            int t = now - e.getValue();
            if (piece.isInstance(o)) {
                pieces++;
                topPiece = Math.max(topPiece, t);
            } else {
                stains++;
                topStain = Math.max(topStain, t);
            }
            it.remove();
        }
    }

    @Override
    public String toString() {
        return pieces + " pedazos, el que mas duro en el piso " + topPiece / 20f + " s; " + stains + " manchas, la que mas duro " + topStain / 20f + " s";
    }
}
