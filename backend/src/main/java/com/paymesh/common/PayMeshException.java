package com.paymesh.common;

import org.springframework.http.HttpStatus;

public class PayMeshException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public PayMeshException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static PayMeshException notFound(String message) {
        return new PayMeshException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static PayMeshException badRequest(String code, String message) {
        return new PayMeshException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static PayMeshException conflict(String code, String message) {
        return new PayMeshException(HttpStatus.CONFLICT, code, message);
    }

    public static PayMeshException unauthorized(String message) {
        return new PayMeshException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
    }

    public static PayMeshException forbidden(String message) {
        return new PayMeshException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }

    public static PayMeshException unprocessable(String code, String message) {
        return new PayMeshException(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
