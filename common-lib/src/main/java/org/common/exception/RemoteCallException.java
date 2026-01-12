package org.common.exception;

import org.springframework.http.HttpStatus;

public class RemoteCallException extends ApiException {
    public RemoteCallException(String message) {
        super(HttpStatus.BAD_GATEWAY, message);
    }
}
