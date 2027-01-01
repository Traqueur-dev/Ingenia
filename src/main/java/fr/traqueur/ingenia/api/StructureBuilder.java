package fr.traqueur.ingenia.api;

import org.bukkit.Material;

/** Draws the blocks around a machine: the layers first, then what their letters are. */
public interface StructureBuilder {

    /**
     * Adds a layer, from bottom to top. The {@code @} is the machine itself, a space accepts anything, and the last row
     * is the front.
     *
     * @param rows the letters, given by {@link Parts#part}
     * @return the next step: another layer, or the first part
     */
    Layers layer(String... rows);

    /** At least one layer is drawn. */
    interface Layers extends StructureBuilder, Parts {}

    /** The letters. */
    interface Parts {

        /**
         * Gives the blocks that fit a letter.
         *
         * @param letter the letter
         * @param block  the block, also shown to the player when it is missing
         * @param others other blocks to choose from
         * @return the last step, which also takes other letters
         */
        Complete part(char letter, Material block, Material... others);

        /**
         * Gives the blocks that fit a letter, by their names.
         *
         * @param letter the letter
         * @param block  the block, such as {@code nexo:casing}, also shown to the player when it is missing
         * @param others other blocks to choose from
         * @return the last step, which also takes other letters
         */
        Complete part(char letter, String block, String... others);
    }

    /** At least one letter is given: this can be used. */
    interface Complete extends Parts {

        /**
         * Shows the outline of the structure with particles and a sound when a player completes it, true by default.
         *
         * @param shown false for nothing
         * @return this step
         */
        Complete effect(boolean shown);
    }
}
