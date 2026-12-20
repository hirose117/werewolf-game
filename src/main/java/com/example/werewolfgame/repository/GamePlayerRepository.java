package com.example.werewolfgame.repository;

import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.mapper.GamePlayerMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class GamePlayerRepository {
    private final GamePlayerMapper gamePlayerMapper;

    public GamePlayerRepository(GamePlayerMapper gamePlayerMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
    }

    // プレイヤーのプリセット
    public void insertGamePlayer(GamePlayer gamePlayer) {
        gamePlayerMapper.insertGamePlayer(gamePlayer);
    }

    // 特定のプレイヤーを選択（ゲーム単位。1ゲームに様々な役職、プレイヤーが存在）
    // 全て選択と同意義
    public List<GamePlayer> getGamePlayers(long gameId){
        return gamePlayerMapper.getGamePlayers(gameId);
    }

    // 参加ユーザを1件取得
    public GamePlayer findByPlayerId(long playerId){
        return gamePlayerMapper.findByPlayerId(playerId);
    }

    // 生死状態の更新
    public void updateGamePlayer(GamePlayer gamePlayer){
        gamePlayerMapper.updateGamePlayer(gamePlayer);
    }
}
