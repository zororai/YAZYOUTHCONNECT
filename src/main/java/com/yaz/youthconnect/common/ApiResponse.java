package com.yaz.youthconnect.common;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.ResponseEntity;

/**
 * Builds the JSON envelope used by every endpoint of the original Django API:
 *
 * <pre>
 * { "success": true, "message": "...", "status_code": 200, "data": ... }
 * </pre>
 *
 * Keys are only written when set, so responses match the Django ones exactly
 * (for example GET /auth/profile/ has no "message" key).
 */
public final class ApiResponse {

    private final Map<String, Object> body = new LinkedHashMap<>();
    private int httpStatus;
    private boolean includeStatusCode = true;

    private ApiResponse(boolean success, int statusCode) {
        body.put("success", success);
        this.httpStatus = statusCode;
    }

    public static ApiResponse success(int statusCode) {
        return new ApiResponse(true, statusCode);
    }

    public static ApiResponse failure(int statusCode) {
        return new ApiResponse(false, statusCode);
    }

    public ApiResponse message(String message) {
        body.put("message", message);
        return this;
    }

    public ApiResponse data(Object data) {
        body.put("data", data);
        return this;
    }

    /** Put an extra top-level key (some Django views return e.g. "count"). */
    public ApiResponse put(String key, Object value) {
        body.put(key, value);
        return this;
    }

    /** Override the HTTP status while keeping "status_code" in the body (Django does this for 204-in-200). */
    public ApiResponse httpStatus(int status) {
        this.httpStatus = status;
        return this;
    }

    /**
     * Many Django admin views return only {success, message, data} with no
     * "status_code" key; call this to reproduce that shape exactly.
     */
    public ApiResponse withoutStatusCode() {
        this.includeStatusCode = false;
        return this;
    }

    public ResponseEntity<Object> build(int statusCodeInBody) {
        Map<String, Object> ordered = new LinkedHashMap<>();
        ordered.put("success", body.get("success"));
        if (body.containsKey("message")) {
            ordered.put("message", body.get("message"));
        }
        if (includeStatusCode) {
            ordered.put("status_code", statusCodeInBody);
        }
        body.forEach((k, v) -> {
            if (!ordered.containsKey(k)) {
                ordered.put(k, v);
            }
        });
        return ResponseEntity.status(httpStatus).body(ordered);
    }

    public ResponseEntity<Object> build() {
        return build(httpStatus);
    }

    // ---- shortcuts -------------------------------------------------------

    public static ResponseEntity<Object> ok(String message, Object data) {
        return success(200).message(message).data(data).build();
    }

    public static ResponseEntity<Object> ok(String message) {
        return success(200).message(message).build();
    }

    public static ResponseEntity<Object> created(String message, Object data) {
        return success(201).message(message).data(data).build();
    }

    public static ResponseEntity<Object> error(int status, String message) {
        return failure(status).message(message).build();
    }

    /** Django admin style: {"success": true, "message": ..., "data": ...} (no status_code). */
    public static ResponseEntity<Object> admin(int status, String message, Object data) {
        return success(status).message(message).data(data).withoutStatusCode().build();
    }

    /** Django admin style without data: {"success": true, "message": ...}. */
    public static ResponseEntity<Object> admin(int status, String message) {
        return success(status).message(message).withoutStatusCode().build();
    }
}
