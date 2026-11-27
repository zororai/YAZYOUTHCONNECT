package com.yaz.youthconnect.common;

/**
 * Thrown anywhere in the app to return the standard error envelope
 * {"success": false, "message": ..., "status_code": ...}.
 * Mirrors DRF's ValidationError / NotFound / PermissionDenied.
 */
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }

    /** DRF ValidationError (400). */
    public static ApiException badRequest(String message) {
        return new ApiException(400, message);
    }

    /** DRF NotAuthenticated / AuthenticationFailed (401). */
    public static ApiException unauthorized(String message) {
        return new ApiException(401, message);
    }

    /** DRF PermissionDenied (403). */
    public static ApiException forbidden(String message) {
        return new ApiException(403, message);
    }

    /** DRF NotFound / get_object_or_404 (404). */
    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    /** Same text DRF's generic views return for a missing object. */
    public static ApiException notFound() {
        return new ApiException(404, "No record found.");
    }
}
