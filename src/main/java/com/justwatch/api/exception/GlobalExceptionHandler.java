package com.justwatch.api.exception;

import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class);


    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("ValidationError")
                .message("Girilen bilgiler geçersiz.")
                .details(fieldErrors)
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        // Kullanıcı girdisi hatası (400), uygulama hatası değil: yığın dökümü logu boğuyordu.
        log.debug("Geçersiz istek: {}", ex.getMessage());

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("BadRequest")
                .message(ex.getMessage())
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    /** Var olmayan adres sunucu hatası değildir (500 dönüyordu). */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleUnknownPath(NoResourceFoundException ex) {
        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.NOT_FOUND.value())
                .error("NotFound")
                .message("Aradığınız adres bulunamadı.")
                .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /** Doğrulama 24 saatliğine kilitli. Ekran geri sayımı gösterebilsin diye kalan süre de döner. */
    @ExceptionHandler(VerificationLockedException.class)
    public ResponseEntity<ApiErrorResponse> handleVerificationLocked(VerificationLockedException ex) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("locked", true);
        details.put("lockedUntil", ex.getLockedUntil() == null ? null : ex.getLockedUntil().toString());
        details.put("retryAfterSeconds", ex.getRetryAfterSeconds());

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.TOO_MANY_REQUESTS.value())
                .error("VerificationLocked")
                .message(ex.getMessage())
                .details(details)
                .build();

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(body);
    }

    /** Hatalı kod: ekranda "kalan deneme hakkı" gösterilebilsin diye sayıyı da döndürürüz. */
    @ExceptionHandler(InvalidVerificationCodeException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCode(InvalidVerificationCodeException ex) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("locked", false);
        details.put("remainingAttempts", ex.getRemainingAttempts());

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("InvalidVerificationCode")
                .message(ex.getMessage())
                .details(details)
                .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiErrorResponse> handleTooManyRequests(TooManyRequestsException ex) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("retryAfterSeconds", ex.getRetryAfterSeconds());

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.TOO_MANY_REQUESTS.value())
                .error(ex.getCode() != null ? ex.getCode() : "TooManyRequests")
                .message(ex.getMessage())
                .details(details)
                .build();

        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);
        if (ex.getRetryAfterSeconds() > 0) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
        }
        return response.body(body);
    }

    /** Canlı kanal açıkken sekme kapandı: yazılacak bir yanıt yok. */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClientGone(AsyncRequestNotUsableException ex) {
        log.debug("İstemci bağlantıyı kapattı: {}", ex.getMessage());
    }

    /** Veritabanı hatasının metni tablo ve sütun adlarını içerir: loglanır, kullanıcıya gösterilmez. */
    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    public ResponseEntity<ApiErrorResponse> handleDatabase(org.springframework.dao.DataAccessException ex) {
        log.error("Veritabanı hatası", ex);
        boolean conflict = ex instanceof org.springframework.dao.DataIntegrityViolationException;
        HttpStatus status = conflict ? HttpStatus.CONFLICT : HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status).body(ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(conflict ? "Bu kayıt zaten var ya da başka bir kayıtla çakışıyor."
                        : "Beklenmeyen bir hata oluştu. Lütfen daha sonra tekrar deneyin.")
                .build());
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorResponse> handleRuntime(RuntimeException ex) {
        ex.printStackTrace();

        HttpStatus status = mapRuntimeToStatus(ex);

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(ex.getMessage())
                .build();

        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleOther(Exception ex) {
        ex.printStackTrace();

        ApiErrorResponse body = ApiErrorResponse.builder()
                .timestamp(Instant.now().toString())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("InternalServerError")
                .message("Beklenmeyen bir hata oluştu. Lütfen daha sonra tekrar deneyin.")
                .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    private HttpStatus mapRuntimeToStatus(RuntimeException ex) {
        // Önce tipe bak: Türkçe mesajlar "not found" gibi kelime içermez.
        if (ex instanceof NotFoundException) return HttpStatus.NOT_FOUND;
        if (ex instanceof ForbiddenException) return HttpStatus.FORBIDDEN;
        if (ex instanceof UnauthorizedException) return HttpStatus.UNAUTHORIZED;

        // Eski davranış: tipi olmayan RuntimeException'lar için mesaja bakılır.
        String msg = ex.getMessage();
        if (msg == null) {
            return HttpStatus.BAD_REQUEST;
        }

        String m = msg.trim().toLowerCase();

        if (m.equals("unauthorized") || m.contains("unauthorized")) {
            return HttpStatus.UNAUTHORIZED;
        }

        if (m.equals("forbidden") || m.contains("forbidden")) {
            return HttpStatus.FORBIDDEN;
        }

        if (m.contains("not found")) {
            return HttpStatus.NOT_FOUND;
        }

        return HttpStatus.BAD_REQUEST;
    }

    public static class ApiErrorResponse {
        private String timestamp;
        private int status;
        private String error;
        private String message;
        private Object details;

        public ApiErrorResponse() {
        }

        public static Builder builder() {
            return new Builder();
        }

        public String getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }

        public int getStatus() {
            return status;
        }

        public void setStatus(int status) {
            this.status = status;
        }

        public String getError() {
            return error;
        }

        public void setError(String error) {
            this.error = error;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public Object getDetails() {
            return details;
        }

        public void setDetails(Object details) {
            this.details = details;
        }

        public static class Builder {
            private final ApiErrorResponse r = new ApiErrorResponse();

            public Builder timestamp(String timestamp) {
                r.setTimestamp(timestamp);
                return this;
            }

            public Builder status(int status) {
                r.setStatus(status);
                return this;
            }

            public Builder error(String error) {
                r.setError(error);
                return this;
            }

            public Builder message(String message) {
                r.setMessage(message);
                return this;
            }

            public Builder details(Object details) {
                r.setDetails(details);
                return this;
            }

            public ApiErrorResponse build() {
                return r;
            }
        }
    }
}