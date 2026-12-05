package com.example.werewolfgame.dto;

import lombok.Data;

@Data
public class GamePlayer {
    private long playerId;     // DB自動生成　→ 後からOptionsで受けとる
    private long gameId;       // ゲーム識別用
    private long userId;       // ログインユーザ識別用
    private String name;
    private long roleId;       // 役職
    private Boolean isAlive;   // 生死判定
    private Integer suspicion; // 疑惑値
}
