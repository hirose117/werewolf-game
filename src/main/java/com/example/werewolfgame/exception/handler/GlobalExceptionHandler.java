package com.example.werewolfgame.exception.handler;


import com.example.werewolfgame.exception.GameNotFoundException;
import com.example.werewolfgame.exception.InvalidGameStateException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpClientErrorException;

// 例外処理の一覧
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 指定されたゲームが存在しない　※404エラー
    @ExceptionHandler(GameNotFoundException.class)
    public ResponseEntity<String> handleNotFoundException(GameNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
    }

    // ゲームの状態が不正　※400エラーの場合
    @ExceptionHandler(InvalidGameStateException.class)
    public ResponseEntity<String> handleInvalidGameStateException(InvalidGameStateException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }

    // 400 BAD_REQUEST（不正な引数が渡された場合：CPU人数など）
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleIllegalArgumentException(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }
}
