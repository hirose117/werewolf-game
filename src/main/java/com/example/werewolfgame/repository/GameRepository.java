package com.example.werewolfgame.repository;

import com.example.werewolfgame.mapper.GameMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GameRepository {
    private final GameMapper gameMapper;

    public GameRepository(GameMapper gameMapper) {
        this.gameMapper = gameMapper;
    }
}
