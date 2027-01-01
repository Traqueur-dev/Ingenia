package fr.traqueur.ingenia.internal.structure;

/** A position from the controller. */
public record Pos(int x, int y, int z) {

    /** A quarter turn around the controller. */
    Pos turn() {
        return new Pos(-z, y, x);
    }

    /** Several quarter turns. */
    Pos turn(int turns) {
        Pos turned = this;
        for (int i = 0; i < turns; i++) {
            turned = turned.turn();
        }
        return turned;
    }

    int distance() {
        return Math.max(Math.abs(y), Math.max(Math.abs(x), Math.abs(z)));
    }
}
