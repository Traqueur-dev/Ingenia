package fr.traqueur.ingenia.internal.structure;

/** A position from the controller. */
public record Pos(int x, int y, int z) {

    /** A quarter turn around the controller. */
    Pos turn() {
        return new Pos(-z, y, x);
    }

    int distance() {
        return Math.max(Math.abs(y), Math.max(Math.abs(x), Math.abs(z)));
    }
}
