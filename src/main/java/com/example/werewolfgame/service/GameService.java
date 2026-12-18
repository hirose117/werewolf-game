package com.example.werewolfgame.service;

import com.example.werewolfgame.dto.Game;
import com.example.werewolfgame.dto.GamePlayer;
import com.example.werewolfgame.dto.Role;
import com.example.werewolfgame.repository.GamePlayerRepository;
import com.example.werewolfgame.repository.GameRepository;
import com.example.werewolfgame.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;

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

    // ======== 勝敗判定 ========
    // 全件取得　（ゲーム単位で取得）
    public List<GamePlayer> getGamePlayers(long gameId){
        return gamePlayerRepository.getGamePlayers(gameId);
    }

    public String checkWinner(long gameId) {
        // 1. プレイヤーリストの取得
        List<GamePlayer> players = gamePlayerRepository.getGamePlayers(gameId);

        // 2. カウント変数の定義
        int werewolfCount = 0;    // 生存している人狼
        int villagerCount = 0;    // 生存している村人

        // 3. ループ処理 (isAlive のチェックと役職ごとのカウント)
        for (GamePlayer player : players){

            // playerが生きているか？
            if(player.getIsAlive()){
                // playerのplayerIdからRoleの情報を取得
                Role role = roleRepository.findById(player.getRoleId());

                // 役職ごとにカウントを増やす
                // チーム名(role.getTeam())を用いて判定
                if("WEREWOLF".equals(role.getTeam())){
                    werewolfCount++;
                } else {
                    villagerCount++;
                }
            }
        }
        // 4. 勝敗判定の return
        if(werewolfCount == 0){
            return  "村人陣営の勝利";
        } else if(werewolfCount >= villagerCount){
            return "人狼陣営の勝利";
        } else{
            return "次のターンへ";
        }
    }
}
