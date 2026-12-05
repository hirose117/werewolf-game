package com.example.werewolfgame.repository;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.mapper.GameMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GameRepository {
    private final GameMapper gameMapper;

    public GameRepository(GameMapper gameMapper) {
        this.gameMapper = gameMapper;
    }

    // ゲームのプリセット
    public void insertGame(Game game){
        gameMapper.insertGame(game);
    }

    // ゲーム情報の取得
    public Game selectGameByGameId(long gameId){
        return gameMapper.selectGameByGameId(gameId);
    }

    // ゲームの更新
    public void updateGame(Game game){
        gameMapper.updateGame(game);
    }
}
