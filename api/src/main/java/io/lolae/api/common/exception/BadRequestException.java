package io.lolae.api.common.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends LolaeApiException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
