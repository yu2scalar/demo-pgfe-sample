package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.exception.CustomException;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns the exceptions of all controllers into the error codes of the API.
 *
 * <ul>
 *   <li>CustomException: the code it carries (business rejections, not-found, bad request).</li>
 *   <li>A database or transaction failure that reaches here (not retried, or retried until
 *       retry.max-retries): 9200 when the transaction may have been committed, otherwise 9300.
 *       "May have been committed" is told by the SQLSTATE: 40003 (the PostgreSQL Frontend's
 *       "commit outcome unknown") or a lost connection (class 08, 57P01), which may have happened
 *       during the COMMIT. The caller checks the outcome before it sends the request again.</li>
 * </ul>
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    // Commit outcome unknown
    public static final int UNKNOWN_TRANSACTION_STATUS = 9200;
    // Database or transaction failure
    public static final int DATABASE_FAILURE = 9300;

    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ApiResponse<Void>> handleCustomException(CustomException ex) {
        ApiResponse<Void> body = ApiResponse.error(ex.getErrorCode(), ex.getMessage());
        body.setTransactionId(ex.getTransactionId());
        return new ResponseEntity<>(body, status(ex.getErrorCode()));
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<ApiResponse<Void>> handleDatabaseFailure(RuntimeException ex) {
        int code = mayHaveCommitted(ex) ? UNKNOWN_TRANSACTION_STATUS : DATABASE_FAILURE;
        return new ResponseEntity<>(ApiResponse.error(code, ex.getMessage()), status(code));
    }

    private static boolean mayHaveCommitted(Throwable ex) {
        for (Throwable c = ex; c != null; c = c.getCause()) {
            if (c instanceof SQLException sqlEx && sqlEx.getSQLState() != null) {
                String state = sqlEx.getSQLState();
                return state.equals("40003") || state.startsWith("08") || state.equals("57P01");
            }
        }
        return false;
    }

    private static HttpStatus status(int code) {
        return switch (code) {
            case 9100, 9400 -> HttpStatus.BAD_REQUEST;
            case 9600 -> HttpStatus.FORBIDDEN;
            case 9700 -> HttpStatus.NOT_FOUND;
            case 9800, 9801, 9802 -> HttpStatus.CONFLICT;
            default -> HttpStatus.INTERNAL_SERVER_ERROR; // 9200, 9300 and others
        };
    }
}
