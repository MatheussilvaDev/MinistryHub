package com.mathdev.ministryhub.infra;

import com.mathdev.ministryhub.exception.ResourceConflictException;
import com.mathdev.ministryhub.exception.ResourceNotFoundException;
import org.jspecify.annotations.Nullable;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler
        extends ResponseEntityExceptionHandler
{

    private final String base = "https://ministryhub.com/problems";

    @ExceptionHandler(ResourceNotFoundException.class)
    private ResponseEntity<ProblemDetail> handleResourceNotFoundError(ResourceNotFoundException e){
        ProblemDetail error = ProblemType.NOT_FOUND.toProblem(e.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(ResourceConflictException.class)
    private ResponseEntity<ProblemDetail> handleResourceConflictError(ResourceConflictException e){
        ProblemDetail error = ProblemType.CONFLICT.toProblem(e.getMessage());

        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail response = ProblemType.VALIDATION.toProblem("Um ou mais campos inválidos.");
        Map<String, String> errorsResponse = new HashMap<>();

        ex.getBindingResult().getFieldErrors().forEach((error)  -> {
           errorsResponse.put(error.getField() , error.getDefaultMessage());
        });

        response.setProperty("errors", errorsResponse);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    //    @ExceptionHandler(MethodArgumentNotValidException.class)
//    private ResponseEntity<ApiErrorMessage> handleMethodArgumentNotValidError(MethodArgumentNotValidException e){
//        ApiErrorMessage error = new ApiErrorMessage(HttpStatus.METHOD_NOT_ALLOWED, e.getMessage());
//        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(error);
//    }
}
