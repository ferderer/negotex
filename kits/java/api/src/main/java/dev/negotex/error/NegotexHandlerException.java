package dev.negotex.error;

import dev.guard4j.error.Guard4jException;

/**
 * Exception thrown by Negotex handlers to signal a handled failure.
 *
 * <p>The processor reads the {@link NegotexError} through {@link #negotexError()}:
 * <ul>
 *   <li>{@code isRetryable()} decides between a retry and the {@code DLQ} outcome in
 *       {@code node_failures}; it follows from the category ({@code SYSTEM} and
 *       {@code EXTERNAL} are retryable)</li>
 *   <li>{@code code()} is written to {@code node_failures.error_type}</li>
 *   <li>{@code message()} is written to {@code node_failures.error_message}</li>
 * </ul>
 * The log context ({@link #log(String, Object)}) is appended to the processor's warning line
 * and is not stored in the audit tables.
 *
 * <p>Usage in a handler:
 * <pre>{@code
 * throw new NegotexHandlerException(LoanError.CREDIT_BUREAU_TIMEOUT)
 *     .log("bureauId", "experian")
 *     .log("timeoutMs", 5000);
 * }</pre>
 *
 * <p>To wrap an underlying cause:
 * <pre>{@code
 * } catch (IOException e) {
 *     throw new NegotexHandlerException(LoanError.CREDIT_BUREAU_TIMEOUT, e)
 *         .log("bureauId", "experian");
 * }
 * }</pre>
 *
 * <p>Payload values are business data: keep them out of the log context and out of messages.
 * A cause whose message can quote payload values is not passed.
 *
 * <p>Any unchecked exception that is <em>not</em> a {@code NegotexHandlerException}
 * is caught by the processor and treated as {@link HandlerError#UNEXPECTED_FAILURE}
 * — retryable, logged at ERROR.
 *
 * @see NegotexError
 * @see HandlerError
 */
public class NegotexHandlerException extends NegotexException {

    /**
     * Create exception with the specified Negotex error code.
     *
     * @param error the error code
     * @throws NullPointerException if error is null
     */
    public NegotexHandlerException(NegotexError error) {
        super(error);
    }

    /**
     * Create exception with the specified Negotex error code and underlying cause.
     *
     * @param error the error code
     * @param cause the underlying cause
     * @throws NullPointerException if error is null
     */
    public NegotexHandlerException(NegotexError error, Throwable cause) {
        super(error, cause);
    }
}
