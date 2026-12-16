package dev.negotex.ops.model;

import java.util.regex.Pattern;

/** Identifier rules shared by parser, validators and the topic planner (ADR-026, ADR-041). */
public final class Ids {

    private static final Pattern ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Pattern VERSION = Pattern.compile("\\d+\\.\\d+\\.\\d+");
    private static final String EDGE_SEPARATOR = "-to-";

    private Ids() {}

    /** Lower-case alphanumeric segments separated by single hyphens. No dots, so IDs are safe inside topic names. */
    public static boolean isValidId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    /**
     * An edge ID {@code a-to-b} is only unambiguous if no hyphen-separated segment of either node ID
     * equals {@code to}. (Checking for the substring {@code -to-} is not enough: {@code a} to {@code to-do}
     * and {@code a-to} to {@code do} would both yield {@code a-to-to-do}.)
     */
    public static boolean hasSegmentTo(String id) {
        for (String segment : id.split("-", -1)) {
            if (segment.equals("to")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isValidVersion(String version) {
        return version != null && VERSION.matcher(version).matches();
    }

    public static String edgeId(String from, String to) {
        return from + EDGE_SEPARATOR + to;
    }
}
