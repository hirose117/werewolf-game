package com.example.werewolfgame.controller;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.dto.GameCreateRequest;
import com.example.werewolfgame.service.GameCreateService;
import com.example.werewolfgame.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

// RestController: JSONを返す為のアノテーション
@RestController
@RequestMapping("/api/games")
public class GameCreateController {
    private final GameCreateService gameCreateService;

    public GameCreateController(GameCreateService gameCreateService) {
        this.gameCreateService = gameCreateService;
    }

    @PostMapping
    // RequestBody: JSON形式のデータを、Javaのオブジェクトに自動で変換
    public ResponseEntity<Game> saveGame(@RequestBody GameCreateRequest request,
                                         UriComponentsBuilder builder) {
        // 1. リクエストから Game オブジェクトを準備
        Game game = new Game();     // インスタンスを作成
        game.setUserId(request.getUserId());

        // 2. サービスを実行し、作成された Game を 'createdGame' 変数で受け取る
        Game createdGame = gameCreateService.createGame(game, request.getCpuCount());

        // 3. 作成された createdGame の ID を使って URI を作成
        URI location = builder.path("/api/games/{id}")
                .buildAndExpand(createdGame.getGameId()).toUri();

        // 4. 201 Created と作成された Game を返す
        return ResponseEntity.created(location).body(createdGame);
    }
}
