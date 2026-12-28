
package com.example.werewolfgame.controller;

import com.example.werewolfgame.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;

    // 単一コンストラクタのため @Autowired は省略可能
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

        Map<String, Object> response =
                gameService.getGameStatus(gameId, humanPlayerId);

        return ResponseEntity.ok(response);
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
                        gameId,
                        attackTargetId,
                        guardTargetId,
                        divineTargetId);

        return ResponseEntity.ok(result);
    }

    // 6. 朝のプレイヤー対話（疑う / かばう）＆進行 API
    @PostMapping("/suspect")
    public ResponseEntity<Map<String, Object>> suspectPlayer(
            @RequestParam long gameId,
            @RequestParam(defaultValue = "0") long targetPlayerId,
            @RequestParam(defaultValue = "SUSPECT") String actionType,
            @RequestParam(required = false) String coRole,
            @RequestParam(defaultValue = "0") long fakeTargetId,
            @RequestParam(required = false) String fakeResult) {

        Map<String, Object> response =
                gameService.interactPlayerAndAdvance(
                        gameId,
                        targetPlayerId,
                        actionType,
                        coRole,
                        fakeTargetId,
                        fakeResult);

        return ResponseEntity.ok(response);
    }

    // 7. オートコンプリート API
    @PostMapping("/auto-complete")
    public ResponseEntity<Map<String, Object>> autoCompleteGame(
            @RequestParam long gameId) {

        Map<String, Object> response =
                gameService.autoCompleteGame(gameId);

        return ResponseEntity.ok(response);
    }
}
