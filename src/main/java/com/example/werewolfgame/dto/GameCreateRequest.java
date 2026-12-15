package com.example.werewolfgame.dto;

import lombok.Data;

// ゲーム開始時の初期設定  ※プレイヤー, CPUの人数
@Data
public class GameCreateRequest {
    private long userId;      // Userと合わせる
    private int cpuCount;
}
