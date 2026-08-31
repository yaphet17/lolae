package io.lolae.api.common.exception;

import org.springframework.http.HttpStatus;

public class LolaeException extends LolaeApiException {

    public LolaeException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }
}
