package com.example.werewolfgame.service;

import com.example.werewolfgame.repository.GameRepository;
import org.springframework.stereotype.Service;

@Service
public class GameService {
    // 役職(ロール)の割当
private  final GameRepository gameRepository;

    public GameService(GameRepository gameRepository) {
        this.gameRepository = gameRepository;
    }
}
