package com.example.werewolfgame.controller;

import com.example.werewolfgame.service.GameService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;

    @Autowired
    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    // 1. 新規ゲーム作成 API
    @PostMapping("/create")
    public ResponseEntity<Map<String, Object>> createGame(
            @RequestParam(defaultValue = "5") int cpuCount) {

        long humanPlayerId = 1L;

        Map<String, Object> response =
                gameService.createNewGame(cpuCount, humanPlayerId);

        return ResponseEntity.ok(response);
    }

    // 2. ゲーム状態取得 API
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getGameStatus(
            @RequestParam long gameId,
            @RequestParam(defaultValue = "1") long humanPlayerId) {

        Map<String, Object> status =
                gameService.getGameStatus(gameId, humanPlayerId);

        return ResponseEntity.ok(status);
    }

    // 3. 朝の議論進行 API
    @PostMapping("/advance-morning")
    public ResponseEntity<Map<String, Object>> advanceMorning(
            @RequestParam long gameId) {

        Map<String, Object> response =
                gameService.advanceMorning(gameId);

        return ResponseEntity.ok(response);
    }

    // 4. 昼の投票処理 API
    @PostMapping("/day-vote")
    public ResponseEntity<String> processDayVote(
            @RequestParam long gameId,
            @RequestParam(defaultValue = "1") long humanPlayerId,
            @RequestParam long humanTargetPlayerId) {

        String result = gameService.processDayVotes(
                gameId, humanPlayerId, humanTargetPlayerId);

        return ResponseEntity.ok(result);
    }

    // 5. 夜の行動処理 API
    @PostMapping("/night-action")
    public ResponseEntity<Map<String, String>> processNightAction(
            @RequestParam long gameId,
            @RequestParam(defaultValue = "0") long attackTargetId,
            @RequestParam(defaultValue = "0") long guardTargetId,
            @RequestParam(defaultValue = "0") long divineTargetId) {

        Map<String, String> result =
                gameService.processNightActions(
                        gameId, attackTargetId, guardTargetId, divineTargetId);

        return ResponseEntity.ok(result);
    }

    // 朝のプレイヤー対話（疑う / かばう）＆進行用 API
    @PostMapping("/suspect")
    @ResponseBody
    public Map<String, Object> suspectPlayer(
            @RequestParam("gameId") long gameId,
            @RequestParam(value = "targetPlayerId", defaultValue = "0") long targetPlayerId,
            @RequestParam(value = "actionType", defaultValue = "SUSPECT") String actionType, // 👈 追加: "SUSPECT" または "SUPPORT"
            @RequestParam(value = "coRole", required = false) String coRole,
            @RequestParam(value = "fakeTargetId", defaultValue = "0") long fakeTargetId,
            @RequestParam(value = "fakeResult", required = false) String fakeResult) {

        // interactPlayerAndAdvance を呼び出すように変更
        return gameService.interactPlayerAndAdvance(
                gameId, targetPlayerId, actionType, coRole, fakeTargetId, fakeResult);
    }

    @PostMapping("/auto-complete")
    public ResponseEntity<Map<String, Object>> suspectPlayer(
            @RequestParam("gameId") long gameId) {

        Map<String, Object> result = gameService.autoCompleteGame(gameId);
        return ResponseEntity.ok(result);
    }
}