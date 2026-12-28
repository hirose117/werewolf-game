package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.repository.GamePlayerRepository;
import com.example.werewolfgame.repository.RoleRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GameAiService {

    private final GamePlayerRepository gamePlayerRepository;
    private final RoleRepository roleRepository;
    private final Random random = new Random();

    // CPUの記憶（日ごとの「かばった対象」「疑った対象」）
    private final Map<Long, Map<Long, Long>> dailySupportedMap = new ConcurrentHashMap<>();
    private final Map<Long, Map<Long, Long>> dailySuspectedMap = new ConcurrentHashMap<>();

    public GameAiService(GamePlayerRepository gamePlayerRepository, RoleRepository roleRepository) {
        this.gamePlayerRepository = gamePlayerRepository;
        this.roleRepository = roleRepository;
    }

    /**
     * 夜の開けて新しい日になった際に、日ごとの記憶をリセット
     */
    public void clearDailyMemory(long gameId) {
        dailySupportedMap.remove(gameId);
        dailySuspectedMap.remove(gameId);
    }

    /**
     * CO・占い結果に対する他プレイヤーのリアクション処理
     */
    public void handleCoReaction(long gameId, GamePlayer coPlayer, GamePlayer targetPlayer, boolean isBlack, List<String> currentTurnLogs, List<GamePlayer> players) {
        if (players == null) return;

        if (targetPlayer != null && Boolean.TRUE.equals(targetPlayer.getIsAlive())) {
            if (isBlack) {
                applySuspicion(targetPlayer, 4);
                currentTurnLogs.add("🚨 占い結果により【" + targetPlayer.getName() + "】さんの疑惑値が大幅に上昇しました！（疑惑値 +4）");
            } else {
                applySuspicion(targetPlayer, -3);
                currentTurnLogs.add("🛡️ 占い結果により【" + targetPlayer.getName() + "】さんの疑惑値が低下しました。（疑惑値 -3）");
            }
        }

        Map<Long, Long> supportedMap = dailySupportedMap.computeIfAbsent(gameId, k -> new ConcurrentHashMap<>());
        Map<Long, Long> suspectedMap = dailySuspectedMap.computeIfAbsent(gameId, k -> new ConcurrentHashMap<>());

        for (GamePlayer p : players) {
            if (p.getPlayerId() == coPlayer.getPlayerId() ||
                    !Boolean.TRUE.equals(p.getIsAlive()) ||
                    "あなた".equals(p.getName())) {
                continue;
            }

            if (supportedMap.containsKey(p.getPlayerId()) || suspectedMap.containsKey(p.getPlayerId())) {
                continue;
            }

            boolean isSupport = random.nextBoolean();
            if (isSupport) {
                supportedMap.put(p.getPlayerId(), coPlayer.getPlayerId());
                currentTurnLogs.add("🤝 【" + p.getName() + "】「【" + coPlayer.getName() + "】さんの発言は信頼できそうです。」（信頼）");
            } else {
                suspectedMap.put(p.getPlayerId(), coPlayer.getPlayerId());
                currentTurnLogs.add("🤨 【" + p.getName() + "】「【" + coPlayer.getName() + "】さんの主張には疑問があります。」（警戒）");
            }
        }
    }

    /**
     * 一般議論フェーズにおけるCPUの発言ロジック
     */
    public void addGeneralCpuSuspectLog(GamePlayer cpu, List<GamePlayer> players, long gameId, List<String> logs) {
        if (random.nextInt(100) >= 50) return;

        Map<Long, Long> supportedMap = dailySupportedMap.computeIfAbsent(gameId, k -> new ConcurrentHashMap<>());
        Map<Long, Long> suspectedMap = dailySuspectedMap.computeIfAbsent(gameId, k -> new ConcurrentHashMap<>());

        Long supportTargetId = supportedMap.get(cpu.getPlayerId());
        Long suspectTargetId = suspectedMap.get(cpu.getPlayerId());

        if (supportTargetId != null) {
            GamePlayer target = findPlayerInList(players, supportTargetId);
            if (target != null && Boolean.TRUE.equals(target.getIsAlive())) {
                applySuspicion(target, -1);
                logs.add("🤝 【" + cpu.getName() + "】「やはり【" + target.getName() + "】さんは信用できると思います。」（疑惑値 -1）");
                return;
            }
        }

        if (suspectTargetId != null) {
            GamePlayer target = findPlayerInList(players, suspectTargetId);
            if (target != null && Boolean.TRUE.equals(target.getIsAlive())) {
                applySuspicion(target, 1); // 疑惑値の上昇を少しマイルドに
                logs.add("🗣️ 【" + cpu.getName() + "】「依然として【" + target.getName() + "】さんの行動が怪しく見えます。」（疑惑値 +2）");
                return;
            }
        }

        List<GamePlayer> validTargets = new ArrayList<>();
        for (GamePlayer p : players) {
            if (Boolean.TRUE.equals(p.getIsAlive()) && p.getPlayerId() != cpu.getPlayerId()) {
                validTargets.add(p);
            }
        }

        if (validTargets.isEmpty()) return;

        long cpuTargetId = decideCpuVoteFromList(cpu, validTargets);
        GamePlayer cpuTarget = findPlayerInList(players, cpuTargetId);

        if (cpuTarget != null && Boolean.TRUE.equals(cpuTarget.getIsAlive())) {
            suspectedMap.put(cpu.getPlayerId(), cpuTarget.getPlayerId());
            applySuspicion(cpuTarget, 2);
            logs.add("🗣️ 【" + cpu.getName() + "】「【" + cpuTarget.getName() + "】さんの行動が怪しく見えます。」（疑惑値 +2）");
        }
    }

    /**
     * CPUの昼投票ターゲット決定
     */
    public long decideCpuVote(GamePlayer cpu, List<GamePlayer> allPlayers) {
        List<GamePlayer> aliveOthers = new ArrayList<>();
        for (GamePlayer p : allPlayers) {
            if (Boolean.TRUE.equals(p.getIsAlive()) && p.getPlayerId() != cpu.getPlayerId()) {
                aliveOthers.add(p);
            }
        }
        return decideCpuVoteFromList(cpu, aliveOthers);
    }

    /**
     * 疑惑値が高いプレイヤーを優先して選択するロジック
     */
    public long decideCpuVoteFromList(GamePlayer cpu, List<GamePlayer> candidates) {
        boolean isCpuWerewolf = isWerewolf(cpu);
        List<GamePlayer> filtered = new ArrayList<>();

        for (GamePlayer p : candidates) {
            if (isCpuWerewolf && isWerewolf(p)) {
                int targetSus = p.getSuspicion() == null ? 0 : p.getSuspicion();
                if (targetSus < 3) continue;
            }
            filtered.add(p);
        }

        if (filtered.isEmpty()) filtered = candidates;

        filtered.sort((p1, p2) -> {
            int s1 = p1.getSuspicion() == null ? 0 : p1.getSuspicion();
            int s2 = p2.getSuspicion() == null ? 0 : p2.getSuspicion();
            return Integer.compare(s2, s1);
        });

        int maxSus = filtered.get(0).getSuspicion() == null ? 0 : filtered.get(0).getSuspicion();
        List<GamePlayer> topSuspects = new ArrayList<>();
        for (GamePlayer p : filtered) {
            int s = p.getSuspicion() == null ? 0 : p.getSuspicion();
            if (s >= maxSus - 1) topSuspects.add(p);
        }

        Collections.shuffle(topSuspects);
        return topSuspects.get(0).getPlayerId();
    }

    /**
     * 騎士CPUの護衛先決定ロジック
     */
    public long decideCpuGuardTarget(GamePlayer guard, List<GamePlayer> allPlayers, List<Long> claimedSeers, List<Long> divinedList) {
        List<GamePlayer> aliveSeers = new ArrayList<>();

        for (GamePlayer p : allPlayers) {
            if (Boolean.TRUE.equals(p.getIsAlive()) && p.getPlayerId() != guard.getPlayerId()) {
                if (claimedSeers.contains(p.getPlayerId())) {
                    aliveSeers.add(p);
                }
            }
        }

        if (!aliveSeers.isEmpty()) {
            Collections.shuffle(aliveSeers);
            return aliveSeers.get(0).getPlayerId();
        }

        GamePlayer randomTarget = findRandomTargetExcluding(allPlayers, guard.getPlayerId(), false, divinedList);
        return randomTarget != null ? randomTarget.getPlayerId() : guard.getPlayerId();
    }

    /**
     * 対象除外ランダムターゲット選択（人狼のターゲット選定をマイルド化）
     */
    public GamePlayer findRandomTargetExcluding(List<GamePlayer> players, long myId, boolean isMeWerewolf, List<Long> divinedList) {
        List<GamePlayer> valid = new ArrayList<>();

        for (GamePlayer p : players) {
            if (Boolean.TRUE.equals(p.getIsAlive()) && p.getPlayerId() != myId) {
                // 人狼の場合は仲間を除外
                if (isMeWerewolf && isWerewolf(p)) continue;
                // 村人・役職者の場合は既に占われた対象を除外
                if (!isMeWerewolf && divinedList != null && divinedList.contains(p.getPlayerId())) continue;

                valid.add(p);
            }
        }

        if (valid.isEmpty()) return null;

        // 人狼の場合：ターゲットの絞り込みを緩やかにしてランダム性を高める
        if (isMeWerewolf) {
            Collections.shuffle(valid);
            // 完全絞り込みではなく、広めの候補からランダムに選ぶことでピンポイントな狙撃を防止
            return valid.get(0);
        }

        // 通常の選定（占い師・騎士など）
        Collections.shuffle(valid);
        return valid.get(0);
    }

    public void applySuspicion(GamePlayer target, int amount) {
        if (target != null && Boolean.TRUE.equals(target.getIsAlive())) {
            int cur = target.getSuspicion() == null ? 0 : target.getSuspicion();
            int newSuspicion = Math.max(0, cur + amount);

            // オブジェクト自身のフィールドを確実に更新
            target.setSuspicion(newSuspicion);

            // DBを更新
            gamePlayerRepository.updateGamePlayer(target);
        }
    }

    public boolean isWerewolf(GamePlayer player) {
        if (player == null) return false;
        if (player.getRoleId() == 1L) return true;

        try {
            var role = roleRepository.findById(player.getRoleId());
            if (role != null) {
                String name = role.getRoleName();
                return "WEREWOLF".equalsIgnoreCase(name) || "人狼".equals(name);
            }
        } catch (Exception ignored) {}
        return false;
    }

    private GamePlayer findPlayerInList(List<GamePlayer> players, long playerId) {
        if (players == null) return null;
        for (GamePlayer p : players) {
            if (p.getPlayerId() == playerId) return p;
        }
        return null;
    }
}