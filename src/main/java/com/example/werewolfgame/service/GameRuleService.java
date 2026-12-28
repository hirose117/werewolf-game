package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.repository.GamePlayerRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class GameRuleService {

    private static final long WEREWOLF_ROLE_ID = 1L;
    private static final long VILLAGER_ROLE_ID = 2L;
    private static final long SEER_ROLE_ID = 3L;
    private static final long BODYGUARD_ROLE_ID = 4L;

    private final GamePlayerRepository gamePlayerRepository;

    public GameRuleService(GamePlayerRepository gamePlayerRepository) {
        this.gamePlayerRepository = gamePlayerRepository;
    }

    /**
     * 勝敗判定 ⚖️
     */
    public String checkWinner(long gameId) {
        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);

        int werewolfCount = 0;
        int citizenCount = 0;

        if (players != null) {
            for (GamePlayer p : players) {
                if (Boolean.TRUE.equals(p.getIsAlive())) {
                    if (p.getRoleId() == WEREWOLF_ROLE_ID) {
                        werewolfCount++;
                    } else {
                        citizenCount++;
                    }
                }
            }
        }

        if (werewolfCount == 0) {
            return "村人陣営の勝利！";
        } else if (werewolfCount >= citizenCount) {
            return "人狼陣営の勝利！";
        }

        return "（ゲーム継続）";
    }

    /**
     * 参加人数に応じた役職IDリストの生成とシャッフル 🃏
     */
    public List<Long> generateShuffledRoleIds(int totalPlayers) {
        List<Long> roleIds = new ArrayList<>();
        int werewolfCount = totalPlayers <= 6 ? 1 : 2;

        for (int i = 0; i < werewolfCount; i++) roleIds.add(WEREWOLF_ROLE_ID);
        if (totalPlayers >= 4) roleIds.add(SEER_ROLE_ID);
        if (totalPlayers >= 5) roleIds.add(BODYGUARD_ROLE_ID);

        while (roleIds.size() < totalPlayers) roleIds.add(VILLAGER_ROLE_ID);
        while (roleIds.size() > totalPlayers) roleIds.remove(roleIds.size() - 1);

        Collections.shuffle(roleIds);
        return roleIds;
    }

    /**
     * 役職英語名の日本語変換 🗣️
     */
    public String convertRoleToJapanese(String role) {
        if (role == null) return "役職";
        return switch (role.toUpperCase()) {
            case "SEER", "FORTUNETELLER" -> "占い師";
            case "BODYGUARD", "HUNTER", "KNIGHT" -> "騎士";
            case "WEREWOLF" -> "人狼";
            case "VILLAGER" -> "村人";
            default -> role;
        };
    }
}