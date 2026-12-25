package dev.negotex.error;

import dev.guard4j.error.Guard4jException;

/**
 * A failure in Negotex, carrying a {@link NegotexError}.
 *
 * <p>Negotex has no client that receives {@link #exposed()} values: context goes to
 * {@link #log(String, Object)} only, and Negotex writes it to its own log lines. Put
 * identifiers there (node, envelope, class names), never payload values, which are business
 * data. Do not attach the message of a caught exception; pass the exception as cause, except
 * where its message can quote payload values: then pass no cause either.
 *
 * <pre>{@code
 * throw new NegotexException(NegotexRuntimeError.HANDLER_CLASS_NOT_FOUND, e)
 *     .log("className", className);
 * }</pre>
 */
public class NegotexException extends Guard4jException {

    /**
     * @param error the error
     * @throws NullPointerException if error is null
     */
    public NegotexException(NegotexError error) {
        super(error);
    }

    /**
     * @param error the error
     * @param cause the underlying cause; it reaches the log with its message and stack trace
     * @throws NullPointerException if error is null
     */
    public NegotexException(NegotexError error, Throwable cause) {
        super(error, cause);
    }

    /**
     * The error as a {@link NegotexError}, for {@code isRetryable()} and {@code code()}.
     * The constructors accept only a {@code NegotexError}, so the cast cannot fail.
     */
    public NegotexError negotexError() {
        return (NegotexError) error();
    }

    /**
     * The log context as {@code " key=value"} pairs in the order of the calls, in the format of
     * Guard4j's error line. Line breaks are escaped, so a value cannot start a log line of its own.
     */
    public String logContextLine() {
        var line = new StringBuilder();
        logContext().forEach((key, value) ->
                line.append(' ').append(oneLine(key)).append('=').append(oneLine(String.valueOf(value))));
        return line.toString();
    }

    private static String oneLine(String text) {
        return text.replace("\r", "\\r").replace("\n", "\\n");
    }
}
