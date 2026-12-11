package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.dto.Role;
import com.example.werewolfgame.repository.GamePlayerRepository;
import com.example.werewolfgame.repository.GameRepository;
import com.example.werewolfgame.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// ======== ゲームの初期設定 ========
// 各ユーザ、ロール等の設定などを作成
@Service
public class GameCreateService {
    private final GameRepository gameRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final RoleRepository roleRepository;

    public GameCreateService(GameRepository gameRepository, GamePlayerRepository gamePlayerRepository, RoleRepository roleRepository) {
        this.gameRepository = gameRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roleRepository = roleRepository;
    }

    // CPUの人数ルール    ※後で、例外処理のディレクトリに移動
    private void validateCpuCount(int cpuCount) {
        if(cpuCount < 5 || cpuCount > 14) {
            throw new IllegalArgumentException("CPUの指定は、5 ～ 14人以内で指定してください");
        }
    }

    // ゲームの初期設定
    private void initAndSaveGame(Game game) {
        game.setDay(1);
        game.setStatus("DAY");
        game.setMeetingTurn(0);
        game.setResult(null);
        gameRepository.insertGame(game);
    }

    // 役職の配列作成
    private List<Role> getShuffledRoles() {
        List<Role> roles = roleRepository.findAllRoles();
        Collections.shuffle(roles);

        return roles;
    }

    // ユーザを作成
    private void createUserPlayers(Game game, Role role) {
        GamePlayer user = new GamePlayer();
        user.setGameId(game.getGameId());
        user.setUserId(game.getUserId());
        user.setName("ユーザ名");
        user.setRoleId(role.getRoleId());  // 役職配布
        user.setIsAlive(true);
        user.setSuspicion(0);

        gamePlayerRepository.insertGamePlayer(user);
    }

    // CPUを作成
    private void createCpuPlayers(Game game, List<Role> roles, int cpuCount) {
        for(int i = 1; i <= cpuCount; i++){
            GamePlayer cpu = new GamePlayer();
            cpu.setGameId(game.getGameId());
            cpu.setRoleId(roles.get(i).getRoleId());
            cpu.setName("CPU" + i);       // ランダムな名前を配列で定義。そこから持ってくる
            cpu.setIsAlive(true);
            cpu.setSuspicion(0);
            gamePlayerRepository.insertGamePlayer(cpu);
        }
    }

    // 各プレイヤーを作成
    @Transactional
    public Game createGame(Game game, int cpuCount){
        // 1. バリデーション    ※CPUの人数指定のルール
        validateCpuCount(cpuCount);

        // 2. Gameの初期設定
        initAndSaveGame(game);

        // 3. 役職の取得とシャッフル
        List<Role> roles = getShuffledRoles();

        // 4. 人間プレイヤーとCPUプレイヤーの生成・保存
        createUserPlayers(game, roles.get(0));
        createCpuPlayers(game, roles, cpuCount);

        return game;
    }
}
