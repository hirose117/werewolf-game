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
import java.util.Map;

// ======== ゲームの初期設定 ========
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

    // CPUの人数ルール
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

    // 人数に応じた役職デッキを作成してシャッフルする
    private List<Role> getShuffledRoles(int totalPlayers) {
        List<Role> allRoles = roleRepository.findAllRoles();

        // ロール名で検索できるようにMapにまとめる
        Role werewolfRole = null;
        Role villagerRole = null;
        Role fortuneTellerRole = null;
        Role hunterRole = null;

        for (Role r : allRoles) {
            if ("WEREWOLF".equalsIgnoreCase(r.getRoleName())) werewolfRole = r;
            else if ("VILLAGER".equalsIgnoreCase(r.getRoleName())) villagerRole = r;
            else if ("FORTUNETELLER".equalsIgnoreCase(r.getRoleName())) fortuneTellerRole = r;
            else if ("HUNTER".equalsIgnoreCase(r.getRoleName())) hunterRole = r;
        }

        List<Role> deck = new ArrayList<>();

        // 1. 必ず入る役職 (占い師: 1人, 猟師: 1人)
        if (fortuneTellerRole != null) deck.add(fortuneTellerRole);
        if (hunterRole != null) deck.add(hunterRole);

        // 2. 人狼の人数設定 (5〜6人村は1人、7人村〜は2人)
        int werewolfCount = (totalPlayers <= 6) ? 1 : 2;
        for (int i = 0; i < werewolfCount; i++) {
            if (werewolfRole != null) deck.add(werewolfRole);
        }

        // 3. 残りの枠をすべて村人で埋める
        int remainingCount = totalPlayers - deck.size();
        for (int i = 0; i < remainingCount; i++) {
            if (villagerRole != null) deck.add(villagerRole);
        }

        // シャッフルしてランダム配分
        Collections.shuffle(deck);
        return deck;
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

    // CPU用の名前リスト
    private static final List<String> CPU_NAMES = List.of(
            "ヘラ", "アポロン", "アルテミス", "アフロディーテ", "ヘルメス",
            "ヘパイストス", "ハデス", "ポセイドン", "アレス", "スサノオ",
            "アマテラス", "イザナギ", "イザナミ", "ウカノミタマ"
    );

    // CPUを作成
    private void createCpuPlayers(Game game, List<Role> roles, int cpuCount) {
        // 名前候補をコピーしてシャッフル
        List<String> shuffledNames = new ArrayList<>(CPU_NAMES);
        Collections.shuffle(shuffledNames);

        for(int i = 1; i <= cpuCount; i++){
            GamePlayer cpu = new GamePlayer();
            cpu.setGameId(game.getGameId());
            cpu.setRoleId(roles.get(i).getRoleId());
            // シャッフルされたリストから順番に名前を取得 (i-1 インデックス)
            cpu.setName(shuffledNames.get(i - 1));
            cpu.setIsAlive(true);
            cpu.setSuspicion(0);
            gamePlayerRepository.insertGamePlayer(cpu);
        }
    }

    // 各プレイヤーを作成
    @Transactional
    public Game createGame(Game game, int cpuCount){
        // 1. バリデーション
        validateCpuCount(cpuCount);

        // 2. Gameの初期設定
        initAndSaveGame(game);

        // 3. 人数に応じた役職の取得とシャッフル (人間1人 + CPU N人)
        int totalPlayers = cpuCount + 1;
        List<Role> roles = getShuffledRoles(totalPlayers);

        // 4. 人間プレイヤーとCPUプレイヤーの生成・保存
        createUserPlayers(game, roles.get(0));
        createCpuPlayers(game, roles, cpuCount);

        return game;
    }
}