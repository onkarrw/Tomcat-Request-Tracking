package com.analytics.exception;

import com.analytics.http.SystemException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class RestExceptionHandler {

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<Map<String, Object>> handleBusiness(BusinessException ex) {
		HttpStatus status = resolveStatus(ex.getHttpStatusCode(), HttpStatus.BAD_REQUEST);
		log.warn("Business error [{}]: {}", ex.getCode(), ex.getMessage());
		return ResponseEntity.status(status)
				.body(Map.of(
						"error", ex.getErrorCode().name().toLowerCase(),
						"code", ex.getCode(),
						"message", ex.getMessage()));
	}

	@ExceptionHandler(SystemException.class)
	public ResponseEntity<Map<String, Object>> handleSystem(SystemException ex) {
		HttpStatus status = resolveStatus(ex.getHttpStatusCode(), HttpStatus.INTERNAL_SERVER_ERROR);
		log.error("System error [{}]: {}", ex.getErrorCode().getCode(), ex.getMessage(), ex);
		return ResponseEntity.status(status)
				.body(Map.of(
						"error", ex.getErrorCode().name().toLowerCase(),
						"code", ex.getErrorCode().getCode(),
						"message", ex.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
		Map<String, String> fields = new LinkedHashMap<>();
		for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
			fields.put(fe.getField(), fe.getDefaultMessage());
		}
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(Map.of("error", "validation_failed", "fields", fields));
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<Map<String, String>> handleUnreadable(HttpMessageNotReadableException ex) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(Map.of("error", "invalid_request_body", "message", ex.getMostSpecificCause().getMessage()));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<Map<String, Object>> handleConstraintViolation(ConstraintViolationException ex) {
		Map<String, String> fields = new LinkedHashMap<>();
		ex.getConstraintViolations()
				.forEach(v -> fields.put(v.getPropertyPath().toString(), v.getMessage()));
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(Map.of("error", "validation_failed", "fields", fields));
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ResponseEntity<Map<String, String>> handleMissingParameter(MissingServletRequestParameterException ex) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(Map.of(
						"error",
						"validation_failed",
						"parameter",
						ex.getParameterName(),
						"message",
						ex.getMessage()));
	}

	private static HttpStatus resolveStatus(Integer httpStatusCode, HttpStatus fallback) {
		if (httpStatusCode == null) {
			return fallback;
		}
		try {
			return HttpStatus.valueOf(httpStatusCode);
		} catch (Exception e) {
			return fallback;
		}
	}
}
