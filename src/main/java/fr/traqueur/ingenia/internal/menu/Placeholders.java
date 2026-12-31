package fr.traqueur.ingenia.internal.menu;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Replaces %progress%, %progress-bar%, %time-left% and %fuel%. A number aims at one input: %progress-3%. */
public final class Placeholders {

    private static final Pattern PLACEHOLDER = Pattern.compile("%(progress-bar|progress|time-left|fuel)(?:-(\\d+))?%");

    /** The progress is from 0 to 1, the times are in ticks. */
    public record Values(double[] progress, int[] left, int fuel) {

        /** Without a number, the input shown is the most advanced one. */
        public int furthest() {
            int best = 0;
            for (int input = 1; input < progress.length; input++) {
                if (progress[input] > progress[best]) {
                    best = input;
                }
            }
            return best;
        }
    }

    private Placeholders() {}

    public static boolean areIn(String text) {
        return PLACEHOLDER.matcher(text).find();
    }

    /** Stops the registration of a type that aims at an input it does not have, or has no image for its bar. */
    public static void check(String text, int inputs, List<String> bar) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            if (matcher.group(2) != null && input(matcher.group(2)) >= inputs || "0".equals(matcher.group(2))) {
                throw new IllegalArgumentException("title: " + matcher.group() + " aims at a missing input");
            }
            if (matcher.group(1).equals("progress-bar") && bar.isEmpty()) {
                throw new IllegalArgumentException("title: %progress-bar% needs the images of the progress bar");
            }
        }
    }

    public static String fill(String text, List<String> bar, Values values) {
        return PLACEHOLDER.matcher(text).replaceAll(match -> {
            int input = match.group(2) == null ? values.furthest() : input(match.group(2));
            return Matcher.quoteReplacement(switch (match.group(1)) {
                case "progress" -> String.valueOf((int) (values.progress()[input] * 100));
                case "progress-bar" -> bar.get(Math.min(bar.size() - 1, (int) (values.progress()[input] * bar.size())));
                case "time-left" -> String.valueOf(Math.ceilDiv(values.left()[input], 20));
                default -> String.valueOf(Math.ceilDiv(values.fuel(), 20));
            });
        });
    }

    private static int input(String number) {
        return number.length() > 2 ? Integer.MAX_VALUE : Integer.parseInt(number) - 1;
    }
}
