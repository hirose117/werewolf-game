package com.example.werewolfgame.exception;

// 状態異常　※400エラー
public class InvalidGameStateException extends RuntimeException {
    public InvalidGameStateException(String message) {
        super(message);
    }
}
