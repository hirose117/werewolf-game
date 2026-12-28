package com.example.werewolfgame.exception;

public class GameArgumentNotValidException extends RuntimeException {
    public GameArgumentNotValidException(String message) {
        super(message);
    }
}
