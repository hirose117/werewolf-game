package com.example.werewolfgame.repository;

import com.example.werewolfgame.mapper.GamePlayerMapper;
import org.springframework.stereotype.Repository;

@Repository
public class GamePlayerRepository {
    private final GamePlayerMapper gamePlayerMapper;

    public GamePlayerRepository(GamePlayerMapper gamePlayerMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
    }
}
