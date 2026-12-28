package com.example.werewolfgame.exception;

// 指定されたゲームが存在しない　※404エラー
public class GameNotFoundException extends RuntimeException {
    public GameNotFoundException(long gameId) {
        super("指定されたIDのゲームが存在しません" +  gameId);
    }
}
