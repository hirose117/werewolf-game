package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.dto.Role;
import com.example.werewolfgame.exception.GameNotFoundException;
import com.example.werewolfgame.exception.InvalidGameStateException;
import com.example.werewolfgame.repository.GamePlayerRepository;
import com.example.werewolfgame.repository.GameRepository;
import com.example.werewolfgame.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GameService {

    private static final long WEREWOLF_ROLE_ID = 1L;
    private static final long SEER_ROLE_ID = 3L;
    private static final long BODYGUARD_ROLE_ID = 4L;

    private static final int MAX_MEETING_TURNS = 3;

    // 内部メモリ管理
    private final Map<Long, List<String>> allGameLogsMap = new ConcurrentHashMap<>();
    private final Map<Long, List<Long>> divinedHistoryMap = new ConcurrentHashMap<>();
    private final Map<Long, List<String>> seerResultsMap = new ConcurrentHashMap<>();
    private final Map<Long, List<Long>> fakeDivinedHistoryMap = new ConcurrentHashMap<>();
    private final Map<Long, Long> lastGuardedMap = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> noVictimLastNightMap = new ConcurrentHashMap<>();
    private final Map<Long, List<Long>> claimedSeersMap = new ConcurrentHashMap<>();


    private final GameRepository gameRepository;
    private final GamePlayerRepository gamePlayerRepository;
    private final RoleRepository roleRepository;
    private final GameRuleService gameRuleService;
    private final GameAiService gameAiService;
    private final Random random = new Random();

    public GameService(
            GameRepository gameRepository,
            GamePlayerRepository gamePlayerRepository,
            RoleRepository roleRepository, GameRuleService gameRuleService, GameAiService gameAiService) {
        this.gameRepository = gameRepository;
        this.gamePlayerRepository = gamePlayerRepository;
        this.roleRepository = roleRepository;
        this.gameRuleService = gameRuleService;
        this.gameAiService = gameAiService;
    }

    public Map<String, Object> getGameStatus(long gameId, long humanPlayerId) {
        Map<String, Object> response = new HashMap<>();
        Game game = gameRepository.selectGameByGameId(gameId);

        // 例外処理 ※404エラー
        if (game == null) {
            throw new GameNotFoundException(gameId);
        }

        response.put("gameId", gameId);
        response.put("status", game.getStatus());
        response.put("day", game.getDay());
        response.put("meetingTurn", game.getMeetingTurn());
        response.put("noVictimLastNight", noVictimLastNightMap.getOrDefault(gameId, false));

        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);
        if (players == null) players = new ArrayList<>();

        response.put("players", players);
        response.put("morningHistory", allGameLogsMap.getOrDefault(gameId, new ArrayList<>()));
        response.put("winnerStatus", gameRuleService.checkWinner(gameId));

        GamePlayer myPlayer = findPlayerInGame(gameId, humanPlayerId);
        if (myPlayer == null) myPlayer = findHumanPlayer(players);

        if (myPlayer != null) {
            Role myRole = roleRepository.findById(myPlayer.getRoleId());
            if (myRole != null) response.put("myRoleName", myRole.getRoleName());

            response.put("myPlayerId", myPlayer.getPlayerId());
            response.put("isAlive", myPlayer.getIsAlive());

            if (myPlayer.getRoleId() == SEER_ROLE_ID) {
                response.put("myDivineHistory", seerResultsMap.getOrDefault(gameId, new ArrayList<>()));
            }

            List<String> partners = new ArrayList<>();
            if (isWerewolf(myPlayer)) {
                for (GamePlayer player : players) {
                    if (player.getPlayerId() != myPlayer.getPlayerId() && isWerewolf(player)) {
                        partners.add(player.getName());
                    }
                }
            }
            response.put("werewolfPartners", partners);
        }

        if ("FINISHED".equalsIgnoreCase(game.getStatus())) {
            response.put("allPlayerRoles", buildFinalRolesList(players));
        }

        return response;
    }

    @Transactional
    public Map<String, Object> advanceMorning(long gameId) {
        return processMorningAdvance(gameId, 0, "SUSPECT", null, 0, null);
    }

    @Transactional
    public Map<String, Object> suspectPlayerAndAdvance(
            long gameId,
            long targetPlayerId,
            String coRole,
            long fakeTargetId,
            String fakeResult) {
        return processMorningAdvance(gameId, targetPlayerId, "SUSPECT", coRole, fakeTargetId, fakeResult);
    }

    @Transactional
    public Map<String, Object> interactPlayerAndAdvance(
            long gameId,
            long targetPlayerId,
            String actionType,
            String coRole,
            long fakeTargetId,
            String fakeResult) {
        return processMorningAdvance(gameId, targetPlayerId, actionType, coRole, fakeTargetId, fakeResult);
    }

    private Map<String, Object> processMorningAdvance(
            long gameId,
            long targetPlayerId,
            String actionType,
            String coRole,
            long fakeTargetId,
            String fakeResult) {

        Map<String, Object> result = new HashMap<>();
        Game game = gameRepository.selectGameByGameId(gameId);

        // === 例外処理 ===
        // 404エラー
        if (game == null) {
            throw new GameNotFoundException(gameId);
        }
        // 400エラー
        if ("FINISHED".equalsIgnoreCase(game.getStatus())) {
            throw new InvalidGameStateException("既にゲームは終了しています。");
        }

        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);
        List<String> currentTurnLogs = new ArrayList<>();
        List<Long> claimedSeers = claimedSeersMap.computeIfAbsent(gameId, k -> new ArrayList<>());

        // =========================================================
        // Step 1: CO（役職名乗り）・占い結果の発言フェーズ
        // =========================================================

        // --- 1-A. CPUのCO判定と発言 ---
        if (players != null) {
            for (GamePlayer cpu : players) {
                if (!"あなた".equals(cpu.getName()) && Boolean.TRUE.equals(cpu.getIsAlive())) {

                    // 本物の占い師CPU
                    if (cpu.getRoleId() == SEER_ROLE_ID) {
                        boolean isSuspicious = (cpu.getSuspicion() != null && cpu.getSuspicion() >= 2);
                        if (!claimedSeers.contains(cpu.getPlayerId()) && ((game.getMeetingTurn() == 1 && random.nextInt(100) < 70) || isSuspicious)) {
                            claimedSeers.add(cpu.getPlayerId());
                            GamePlayer divineTarget = gameAiService.findRandomTargetExcluding(
                                    players, cpu.getPlayerId(), false,
                                    divinedHistoryMap.getOrDefault(gameId, Collections.emptyList()));
                            if (divineTarget != null) {
                                recordDivinedTarget(gameId, divineTarget.getPlayerId());
                                boolean isBlack = isWerewolf(divineTarget);
                                String res = isBlack ? "人狼" : "村人";
                                currentTurnLogs.add("🔮 【" + cpu.getName() + "】「私が【占い師】です！昨夜【" + divineTarget.getName() + "】さんを占ったら【" + res + "】でした！」");
                                gameAiService.handleCoReaction(gameId, cpu, divineTarget, isBlack, currentTurnLogs, players);
                            } else {
                                currentTurnLogs.add("🔮 【" + cpu.getName() + "】「私が【占い師】です！」");
                                gameAiService.handleCoReaction(gameId, cpu, null, false, currentTurnLogs, players);
                            }
                        }
                    }
                    // 騎士CPU
                    else if (cpu.getRoleId() == BODYGUARD_ROLE_ID) {
                        boolean noVictim = noVictimLastNightMap.getOrDefault(gameId, false);
                        if (noVictim && game.getMeetingTurn() == 1) {
                            Long guardedId = lastGuardedMap.get(gameId);
                            GamePlayer guarded = guardedId != null ? findPlayerInGame(gameId, guardedId) : null;
                            String name = guarded != null ? guarded.getName() : "誰か";
                            currentTurnLogs.add("🛡️ 【" + cpu.getName() + "】「私が【騎士】です！昨夜【" + name + "】さんを守りました！」");
                            gameAiService.handleCoReaction(gameId, cpu, guarded, false, currentTurnLogs, players);
                        }
                    }
                    // 人狼CPUの騙りCO
                    else if (isWerewolf(cpu)) {
                        boolean isSuspicious = (cpu.getSuspicion() != null && cpu.getSuspicion() >= 2);
                        if (!claimedSeers.contains(cpu.getPlayerId()) && ((game.getMeetingTurn() == 1 && random.nextInt(100) < 30) || (isSuspicious && random.nextInt(100) < 40))) {
                            claimedSeers.add(cpu.getPlayerId());
                            GamePlayer fakeTarget = gameAiService.findRandomTargetExcluding(
                                    players, cpu.getPlayerId(), true,
                                    divinedHistoryMap.getOrDefault(gameId, Collections.emptyList()));
                            String fakeName = fakeTarget != null ? fakeTarget.getName() : "村人";
                            boolean isFakeBlack = random.nextBoolean();
                            String fakeRes = isFakeBlack ? "人狼" : "村人";
                            currentTurnLogs.add("🔮 【" + cpu.getName() + "】「私が【占い師】です！昨夜【" + fakeName + "】さんを占ったら【" + fakeRes + "】でした！」");
                            gameAiService.handleCoReaction(gameId, cpu, fakeTarget, isFakeBlack, currentTurnLogs, players);
                        }
                    }
                }
            }
        }

        // --- 1-B. ユーザーのCO発言 ---
        if (coRole != null && !coRole.trim().isEmpty()) {
            String roleUpper = coRole.toUpperCase();
            GamePlayer me = findHumanPlayer(players);

            if ("SEER".equals(roleUpper) || "FORTUNETELLER".equals(roleUpper)) {
                if (me != null && !claimedSeers.contains(me.getPlayerId())) {
                    claimedSeers.add(me.getPlayerId());
                }

                if (me != null && me.getRoleId() == SEER_ROLE_ID) {
                    List<String> divines = seerResultsMap.getOrDefault(gameId, new ArrayList<>());
                    if (!divines.isEmpty()) {
                        String latestResult = divines.get(divines.size() - 1);
                        currentTurnLogs.add("🔮 【あなた】「" + latestResult + "」");
                    } else {
                        currentTurnLogs.add("🔮 【あなた】「私が【占い師】です！」");
                    }
                    gameAiService.handleCoReaction(gameId, me, null, false, currentTurnLogs, players);
                } else {
                    if (fakeTargetId > 0) {
                        GamePlayer target = findPlayerInGame(gameId, fakeTargetId);
                        String targetName = target != null ? target.getName() : "誰か";
                        boolean isBlack = "WEREWOLF".equalsIgnoreCase(fakeResult);
                        String resJp = isBlack ? "人狼" : "村人";

                        List<Long> fakes = fakeDivinedHistoryMap.computeIfAbsent(gameId, k -> new ArrayList<>());
                        if (!fakes.contains(fakeTargetId)) fakes.add(fakeTargetId);

                        currentTurnLogs.add("🔮 【あなた】「昨夜【" + targetName + "】さんを占ったら【" + resJp + "】でした！」");
                        gameAiService.handleCoReaction(gameId, me, target, isBlack, currentTurnLogs, players);
                    } else {
                        currentTurnLogs.add("🔮 【あなた】「私が【占い師】です！」");
                        gameAiService.handleCoReaction(gameId, me, null, false, currentTurnLogs, players);
                    }
                }

            } else if ("BODYGUARD".equals(roleUpper) || "HUNTER".equals(roleUpper) || "KNIGHT".equals(roleUpper)) {
                if (me != null && me.getRoleId() == BODYGUARD_ROLE_ID) {
                    Long guardedId = lastGuardedMap.get(gameId);
                    GamePlayer guardedPlayer = guardedId != null ? findPlayerInGame(gameId, guardedId) : null;
                    String guardedName = guardedPlayer != null ? guardedPlayer.getName() : "誰か";
                    currentTurnLogs.add("🛡️ 【あなた】「私が【騎士】です！昨夜【" + guardedName + "】さんを守り、犠牲者を防ぎました！」");
                    gameAiService.handleCoReaction(gameId, me, guardedPlayer, false, currentTurnLogs, players);
                } else {
                    GamePlayer fakeTarget = fakeTargetId > 0 ? findPlayerInGame(gameId, fakeTargetId) : null;
                    String fakeName = fakeTarget != null ? fakeTarget.getName() : "誰か";
                    currentTurnLogs.add("🛡️ 【あなた】「私が【騎士】です！昨夜【" + fakeName + "】さんを守りました！」");
                    gameAiService.handleCoReaction(gameId, me, fakeTarget, false, currentTurnLogs, players);
                }
            }
        }

        // =========================================================
        // Step 2: CPUの疑惑値加減算 & 一般議論発言フェーズ
        // =========================================================
        if (players != null) {
            for (GamePlayer cpu : players) {
                if (!"あなた".equals(cpu.getName()) && Boolean.TRUE.equals(cpu.getIsAlive())) {
                    gameAiService.addGeneralCpuSuspectLog(cpu, players, gameId, currentTurnLogs);
                }
            }
        }

        // =========================================================
        // Step 3: ユーザーの行動（疑う / かばう）処理フェーズ
        // =========================================================
        if (targetPlayerId > 0) {
            GamePlayer target = findPlayerInGame(gameId, targetPlayerId);

            if (target != null && Boolean.TRUE.equals(target.getIsAlive())) {
                if ("SUPPORT".equalsIgnoreCase(actionType)) {
                    // かばう処理（疑惑値 -1）
                    gameAiService.applySuspicion(target, -1);
                    currentTurnLogs.add("🤝 【あなた】「【" + target.getName() + "】さんの発言は信頼できそうです。」（疑惑値 -1）");
                } else {
                    // 疑う処理（疑惑値 +2：メリハリをつける）
                    gameAiService.applySuspicion(target, 2);
                    currentTurnLogs.add("🗣️ 【あなた】「【" + target.getName() + "】さんの行動が怪しく見えます。」（疑惑値 +2）");
                }
            }
        } else if (coRole == null || coRole.trim().isEmpty()) {
            currentTurnLogs.add("💬 【あなた】は静かに様子を見ています。");
        }

        // ログ保持 & ターン更新
        List<String> history = allGameLogsMap.computeIfAbsent(gameId, k -> new ArrayList<>());
        history.add("--- Day " + game.getDay() + " 朝の議論 (ターン " + game.getMeetingTurn() + ") ---");
        history.addAll(currentTurnLogs);

        result.put("suspectLogs", currentTurnLogs);
        result.put("morningHistory", history);

        int currentTurn = game.getMeetingTurn();
        if (currentTurn < MAX_MEETING_TURNS) {
            game.setMeetingTurn(currentTurn + 1);
        } else {
            game.setStatus("DAY");
        }

        gameRepository.updateGame(game);

        result.put("success", true);
        result.put("status", game.getStatus());
        result.put("meetingTurn", game.getMeetingTurn());
        result.put("winnerStatus", gameRuleService.checkWinner(gameId));

        return result;
    }

    @Transactional
    public String processDayVotes(long gameId, long humanPlayerId, long humanTargetPlayerId) {
        Game game = gameRepository.selectGameByGameId(gameId);

        // === 例外処理 ===
        // 404エラー
        if (game == null) {
            throw new GameNotFoundException(gameId);
        }
        // 400エラー
        if (!"DAY".equalsIgnoreCase(game.getStatus())) {
            throw new InvalidGameStateException("昼の投票フェーズではありません。");
        }

        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);
        GamePlayer humanPlayer = findPlayerInGame(gameId, humanPlayerId);
        if (humanPlayer == null) humanPlayer = findHumanPlayer(players);

        Map<Long, Integer> voteMap = new HashMap<>();
        if (players != null) {
            for (GamePlayer player : players) {
                if (Boolean.TRUE.equals(player.getIsAlive())) {
                    voteMap.put(player.getPlayerId(), 0);
                }
            }
        }

        if (humanPlayer != null && Boolean.TRUE.equals(humanPlayer.getIsAlive())) {
            if (voteMap.containsKey(humanTargetPlayerId)) {
                voteMap.merge(humanTargetPlayerId, 1, Integer::sum);
            }
        }

        if (players != null) {
            for (GamePlayer player : players) {
                if (Boolean.TRUE.equals(player.getIsAlive())) {
                    boolean isHuman = humanPlayer != null && player.getPlayerId() == humanPlayer.getPlayerId();
                    if (!isHuman) {
                        long targetId = gameAiService.decideCpuVote(player, players);
                        if (voteMap.containsKey(targetId)) {
                            voteMap.merge(targetId, 1, Integer::sum);
                        }
                    }
                }
            }
        }

        int maxVotes = -1;
        List<Long> topCandidates = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : voteMap.entrySet()) {
            int votes = entry.getValue();
            if (votes > maxVotes) {
                maxVotes = votes;
                topCandidates.clear();
                topCandidates.add(entry.getKey());
            } else if (votes == maxVotes) {
                topCandidates.add(entry.getKey());
            }
        }

        if (topCandidates.isEmpty()) return "投票対象がいません。";

        Collections.shuffle(topCandidates);
        long executedPlayerId = topCandidates.get(0);
        executePlayerInGame(gameId, executedPlayerId);

        GamePlayer executedPlayer = findPlayerInGame(gameId, executedPlayerId);
        String executedName = executedPlayer != null ? executedPlayer.getName() : "対象者";

        List<String> logs = allGameLogsMap.computeIfAbsent(gameId, k -> new ArrayList<>());
        logs.add("⚖️ 【追放結果】" + executedName + " が村人の投票により追放されました。");

        String winnerResult = gameRuleService.checkWinner(gameId);

        if ("（ゲーム継続）".equals(winnerResult)) {
            game.setStatus("NIGHT");
        } else {
            game.setStatus("FINISHED");
        }

        gameRepository.updateGame(game);
        return executedName + " が追放されました。" + winnerResult;
    }

    @Transactional
    public Map<String, String> processNightActions(
            long gameId,
            long attackTargetId,
            long guardTargetId,
            long divineTargetId) {

        Map<String, String> result = new HashMap<>();
        Game game = gameRepository.selectGameByGameId(gameId);

        // === 例外処理 ===
        // 404エラー
        if (game == null) {
            throw new GameNotFoundException(gameId);
        }
        // 400エラー
        if (!"NIGHT".equalsIgnoreCase(game.getStatus())) {
            throw new InvalidGameStateException("夜の行動フェーズではありません。");
        }

        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);

        // 夜の間に疑惑値およびその日の思考記憶（かばう/疑う）をクリア
        if (players != null) {
            for (GamePlayer p : players) {
                p.setSuspicion(0);
                gamePlayerRepository.updateGamePlayer(p);
            }
        }
        // 疑惑値を持ち越さない
        gameAiService.clearDailyMemory(gameId);

        if (divineTargetId > 0) {
            GamePlayer divineTarget = findPlayerInGame(gameId, divineTargetId);
            if (divineTarget != null) {
                recordDivinedTarget(gameId, divineTargetId);
                String isWolfStr = isWerewolf(divineTarget) ? "人狼" : "村人";
                String msg = "昨夜【" + divineTarget.getName() + "】さんを占ったら【" + isWolfStr + "】でした。";

                List<String> divines = seerResultsMap.computeIfAbsent(gameId, k -> new ArrayList<>());
                divines.add(msg);

                result.put("myDivineResult", "【占い結果】" + divineTarget.getName() + " さんは「" + isWolfStr + "」でした。");
            }
        }

        long finalGuardTargetId = guardTargetId;
        if (finalGuardTargetId <= 0) {
            GamePlayer aliveGuard = findAliveBodyguard(players);
            if (aliveGuard != null && !"あなた".equals(aliveGuard.getName())) {
                List<Long> claimedSeers = claimedSeersMap.computeIfAbsent(gameId, k -> new ArrayList<>());
                List<Long> divinedList = divinedHistoryMap.getOrDefault(gameId, new ArrayList<>());

                finalGuardTargetId = gameAiService.decideCpuGuardTarget(aliveGuard, players, claimedSeers, divinedList);
            }
        }
        if (finalGuardTargetId > 0) {
            lastGuardedMap.put(gameId, finalGuardTargetId);
        }

        long finalAttackTargetId = attackTargetId;
        if (finalAttackTargetId <= 0) {
            GamePlayer wolf = findAliveWerewolf(players);
            if (wolf != null) {
                List<Long> divinedList = divinedHistoryMap.getOrDefault(gameId, new ArrayList<>());
                // 人狼CPUの仲間誤射は避けつつも、ランダム選定の幅を広げる（または単に他プレイヤーを対象にする）
                GamePlayer target = gameAiService.findRandomTargetExcluding(players, wolf.getPlayerId(), true, divinedList);

                if (target != null) finalAttackTargetId = target.getPlayerId();
            }
        }

        List<String> globalLogs = allGameLogsMap.computeIfAbsent(gameId, k -> new ArrayList<>());
        globalLogs.add("--- Day " + (game.getDay() + 1) + " 朝の出来事 ---");

        if (finalAttackTargetId > 0 && finalAttackTargetId != finalGuardTargetId) {
            GamePlayer victim = findPlayerInGame(gameId, finalAttackTargetId);
            if (victim != null && Boolean.TRUE.equals(victim.getIsAlive())) {
                victim.setIsAlive(false);
                gamePlayerRepository.updateGamePlayer(victim);

                String msg = victim.getName() + " が犠牲になりました。";
                result.put("publicMessage", msg);
                globalLogs.add("🩸 昨夜の出来事: " + msg);
                noVictimLastNightMap.put(gameId, false);
            }
        } else {
            String msg = "昨夜は誰も死にませんでした。（護衛成功または失敗）";
            result.put("publicMessage", msg);
            globalLogs.add("🛡️ 昨夜の出来事: 犠牲者はいませんでした！");
            noVictimLastNightMap.put(gameId, true);
        }

        String winnerStatus = gameRuleService.checkWinner(gameId);
        result.put("winnerStatus", winnerStatus);

        if ("（ゲーム継続）".equals(winnerStatus)) {
            game.setDay(game.getDay() + 1);
            game.setMeetingTurn(1);
            game.setStatus("MORNING");
        } else {
            game.setStatus("FINISHED");
        }

        gameRepository.updateGame(game);
        result.put("status", game.getStatus());
        result.put("day", String.valueOf(game.getDay()));

        return result;
    }

    // クラスの定数として名前リストを定義
    private static final List<String> CPU_NAMES = List.of(
            "アマテラス", "ニニギ", "イザナミ", "ツクヨミ", "スサノオ",
            "オオクニ", "スクナ", "コトシロ", "クシナ", "サクヤ"
    );

    @Transactional
    public Map<String, Object> createNewGame(int cpuCount, long humanPlayerId) {

        // === 例外処理 ===
        // フロントのエラーのため、400エラー
        if (cpuCount < 1 || cpuCount > 19) {
            throw new IllegalArgumentException("CPU人数は1～19人で指定してください。");
        }

        Map<String, Object> response = new HashMap<>();
        int totalPlayers = cpuCount + 1;
        Game newGame = new Game();
        newGame.setDay(1);
        newGame.setMeetingTurn(1);
        newGame.setStatus("MORNING");

        gameRepository.insertGame(newGame);

        long gameId = newGame.getGameId();
        clearGameMemory(gameId);

        List<Long> roleIds = gameRuleService.generateShuffledRoleIds(totalPlayers);

        // プレイヤー（あなた）の作成
        GamePlayer human = new GamePlayer();
        human.setGameId(gameId);
        human.setPlayerId(humanPlayerId);
        human.setName("あなた");
        human.setRoleId(roleIds.get(0));
        human.setIsAlive(true);
        human.setSuspicion(0);
        gamePlayerRepository.insertGamePlayer(human);

        // CPU名前リストのシャッフル
        List<String> shuffledNames = new ArrayList<>(CPU_NAMES);
        Collections.shuffle(shuffledNames);

        // CPUプレイヤーの作成
        for (int i = 1; i <= cpuCount; i++) {
            GamePlayer cpu = new GamePlayer();
            cpu.setGameId(gameId);
            cpu.setPlayerId(humanPlayerId + i);

            // 名前リストから順番に割り当て（10人を超える場合は番号付き）
            String cpuName;
            if (i <= shuffledNames.size()) {
                cpuName = shuffledNames.get(i - 1);
            } else {
                cpuName = shuffledNames.get((i - 1) % shuffledNames.size()) + (i / shuffledNames.size() + 1);
            }
            cpu.setName(cpuName);

            cpu.setRoleId(roleIds.get(i));
            cpu.setIsAlive(true);
            cpu.setSuspicion(0);
            gamePlayerRepository.insertGamePlayer(cpu);
        }

        List<GamePlayer> allPlayers = gamePlayerRepository.getGamePlayers(gameId);

        for (GamePlayer p : allPlayers) {
            if (p.getRoleId() == SEER_ROLE_ID) {
                GamePlayer target = gameAiService.findRandomTargetExcluding(allPlayers, p.getPlayerId(), false, Collections.emptyList());
                if (target != null) {
                    recordDivinedTarget(gameId, target.getPlayerId());
                    String resStr = isWerewolf(target) ? "人狼" : "村人";
                    String logMsg = "昨夜【" + target.getName() + "】さんを占ったら【" + resStr + "】でした。";

                    if ("あなた".equals(p.getName())) {
                        seerResultsMap.computeIfAbsent(gameId, k -> new ArrayList<>()).add(logMsg);
                    }
                }
            }
        }

        List<String> initLogs = allGameLogsMap.computeIfAbsent(gameId, k -> new ArrayList<>());
        initLogs.add("🎮 新しいゲームが開始されました。（参加人数: " + totalPlayers + "人）");

        response.put("success", true);
        response.put("gameId", gameId);
        response.put("status", "MORNING");
        response.put("playerCount", totalPlayers);

        return response;
    }

    @Transactional
    public Map<String, Object> autoCompleteGame(long gameId) {
        Game game = gameRepository.selectGameByGameId(gameId);

        // 🚨 例外処理に置き換え
        if (game == null) {
            throw new GameNotFoundException(gameId);
        }

        // try-catch を除去し、予期せぬエラーはそのまま上に投げる
        int maxLoop = 50;
        while ("（ゲーム継続）".equals(gameRuleService.checkWinner(gameId)) && maxLoop-- > 0) {
            String status = game.getStatus();

            if ("MORNING".equalsIgnoreCase(status)) {
                game.setStatus("DAY");
                gameRepository.updateGame(game);
            } else if ("DAY".equalsIgnoreCase(status)) {
                processDayVotes(gameId, 0, 0);
            } else if ("NIGHT".equalsIgnoreCase(status)) {
                processNightActions(gameId, 0, 0, 0);
            }

            game = gameRepository.selectGameByGameId(gameId);
        }

        String finalWinner = gameRuleService.checkWinner(gameId);
        game.setStatus("FINISHED");
        gameRepository.updateGame(game);

        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("status", "FINISHED");
        result.put("winnerStatus", finalWinner);
        result.put("allPlayerRoles", buildFinalRolesList(players));

        return result;
    }

    private List<Map<String, Object>> buildFinalRolesList(List<GamePlayer> players) {
        List<Map<String, Object>> finalRoles = new ArrayList<>();

        if (players != null) {
            for (GamePlayer p : players) {
                Map<String, Object> info = new HashMap<>();

                info.put("name", p.getName());
                Role r = roleRepository.findById(p.getRoleId());

                info.put(
                        "roleName",
                        r != null ? gameRuleService.convertRoleToJapanese(r.getRoleName()) : "不明"
                );
                info.put(
                        "isAlive",
                        Boolean.TRUE.equals(p.getIsAlive()) ? "生存" : "死亡"
                );
                finalRoles.add(info);
            }
        }
        return finalRoles;
    }

    private void clearGameMemory(long gameId) {
        allGameLogsMap.remove(gameId);
        divinedHistoryMap.remove(gameId);
        seerResultsMap.remove(gameId);
        fakeDivinedHistoryMap.remove(gameId);
        lastGuardedMap.remove(gameId);
        noVictimLastNightMap.remove(gameId);
        claimedSeersMap.remove(gameId);
        gameAiService.clearDailyMemory(gameId);
    }

    private void recordDivinedTarget(long gameId, long targetId) {
        divinedHistoryMap.computeIfAbsent(gameId, k -> new ArrayList<>()).add(targetId);
    }

    private void executePlayerInGame(long gameId, long playerId) {
        GamePlayer player = findPlayerInGame(gameId, playerId);
        if (player != null) {
            player.setIsAlive(false);
            gamePlayerRepository.updateGamePlayer(player);
        }
    }

    private GamePlayer findPlayerInGame(long gameId, long playerId) {
        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);
        if (players == null) return null;
        for (GamePlayer player : players) {
            if (player.getPlayerId() == playerId) return player;
        }
        return null;
    }

    private GamePlayer findHumanPlayer(List<GamePlayer> players) {
        if (players == null) return null;
        for (GamePlayer player : players) {
            if ("あなた".equals(player.getName())) return player;
        }
        return null;
    }

    // 人狼判定は GameAiService と共通化し、GameService 内からも利用できるようにする
    private boolean isWerewolf(GamePlayer player) {
        return player != null
                && (player.getRoleId() == WEREWOLF_ROLE_ID
                || gameAiService.isWerewolf(player));
    }

    private GamePlayer findAliveWerewolf(List<GamePlayer> players) {
        if (players == null) return null;
        for (GamePlayer p : players) {
            if (isWerewolf(p) && Boolean.TRUE.equals(p.getIsAlive())) return p;
        }
        return null;
    }

    private GamePlayer findAliveBodyguard(List<GamePlayer> players) {
        if (players == null) return null;
        for (GamePlayer p : players) {
            if (p.getRoleId() == BODYGUARD_ROLE_ID && Boolean.TRUE.equals(p.getIsAlive())) return p;
        }
        return null;
    }
}