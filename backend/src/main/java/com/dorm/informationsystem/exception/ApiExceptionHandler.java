package com.dorm.informationsystem.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import com.dorm.informationsystem.exception.AuthExceptions;

import java.util.Map;
import java.util.NoSuchElementException;
import java.util.ArrayList;
import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> notFound(NoSuchElementException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
        List<String> parts = new ArrayList<>();
        for (FieldError e : ex.getBindingResult().getFieldErrors()) {
            parts.add(e.getField() + ": " + e.getDefaultMessage());
        }
        String msg = String.join(", ", parts);
        return ResponseEntity.badRequest().body(Map.of("message", msg));
    }

    /** A database rule was violated (e.g. a date check). Shows a readable message instead of a bare 500. */
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "The change conflicts with existing data and was not saved. Check the dates and try again."));
    }

    /** Two saves touched the same room at the same moment and the database stopped one of them. */
    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, String>> lockConflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "Another change to the same room was being saved at the same time. Try again."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> tooLarge() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of("message", "The file is too large (maximum 5 MB)."));
    }
    @ExceptionHandler(AuthExceptions.AccessEnded.class)
    public ResponseEntity<Map<String, String>> accessEnded(AuthExceptions.AccessEnded ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(AuthExceptions.InvalidCredentials.class)
    public ResponseEntity<Map<String, String>> invalidCredentials(AuthExceptions.InvalidCredentials ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", ex.getMessage()));
    }

}