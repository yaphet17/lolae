package io.lolae.api.common.exception;

import org.springframework.http.HttpStatus;

/** Generic 500 for unexpected internal failures. */
public class LolaeException extends LolaeApiException {

    public LolaeException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }
}
