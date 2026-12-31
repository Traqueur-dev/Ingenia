package fr.traqueur.ingenia.api;

import java.util.List;

/**
 * What a {@link MachineLoader} did.
 *
 * @param loaded   the machines read from the files
 * @param failures what is wrong in the other files
 */
public record LoadReport(List<MachineType> loaded, List<Failure> failures) {

    /**
     * Something wrong in a file.
     *
     * @param file    the file, from the folder of the plugin
     * @param message the field and what is wrong with it
     */
    public record Failure(String file, String message) {

        @Override
        public String toString() {
            return file + ": " + message;
        }
    }
}
