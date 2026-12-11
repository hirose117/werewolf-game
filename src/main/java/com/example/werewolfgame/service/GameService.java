package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.dto.Role;
import com.example.werewolfgame.repository.GamePlayerRepository;
import com.example.werewolfgame.repository.GameRepository;
import com.example.werewolfgame.repository.RoleRepository;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

// ======== ゲーム進行、ロジック ========
@Service
public class GameService {

    private  final GameRepository gameRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final RoleRepository roleRepository;

    public GameService(GameRepository gameRepository, GamePlayerRepository gamePlayerRepository, RoleRepository roleRepository) {
        this.gameRepository = gameRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roleRepository = roleRepository;
    }


}
