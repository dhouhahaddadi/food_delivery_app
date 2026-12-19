package com.foodexpress.deliveryservice.exception;

/** Un service distant a répondu, mais sa réponse est inexploitable (502). */
public class BadGatewayException extends RuntimeException {

    public BadGatewayException(String message) {
        super(message);
    }
}
