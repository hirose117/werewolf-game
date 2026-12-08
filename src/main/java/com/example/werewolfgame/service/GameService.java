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

    // 新規ゲーム作成
    public Game saveGame(Game game, int cpuCount) {

        // 1. 人数のチェック（最小・最大人数のバリデーション）
        if(cpuCount < 5 || cpuCount > 14) {
            throw new IllegalArgumentException("CPUの指定は、5～14人以内で設定してください");
        }

        // 2. Gameの保存 (初期値をセット)
        game.setDay(1);
        game.setStatus("DAY");
        game.setMeetingTurn(0);
        game.setResult(null);
        gameRepository.insertGame(game);


        // 3. 役職のシャッフル
        // 全役職を取得
        List<Role> roles = roleRepository.findAllRoles();
        Collections.shuffle(roles);

        // 4. ユーザの作成
        GamePlayer user = new GamePlayer();
        user.setGameId(game.getGameId());
        user.setUserId(game.getUserId());
        user.setName("ユーザ名");
        user.setRoleId(roles.get(0).getRoleId());  // ユーザ1人の作成と役職配布
        user.setIsAlive(true);
        user.setSuspicion(0);

        gamePlayerRepository.insertGamePlayer(user);

        // idが足されたgameを返却
        return game;    // returnより下に書かれた部分は実行されない
    }

}
