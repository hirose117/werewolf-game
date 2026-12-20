package com.example.werewolfgame.mapper;

import com.example.werewolfgame.dto.GamePlayer;
import org.apache.ibatis.annotations.*;

import java.util.List;

// プレイヤーの登録・更新
@Mapper
public interface GamePlayerMapper {
    // プレイヤーの追加
    @Insert("INSERT INTO game_players(game_id, user_id, name, role_id, is_alive, suspicion) VALUES (#{gameId}, #{userId}, #{name}, #{roleId}, #{isAlive}, #{suspicion})")
    @Options(useGeneratedKeys = true, keyProperty = "playerId")
    void insertGamePlayer(GamePlayer gamePlayer);

    // 特定ゲームの全プレイヤーの取得 (game_idを指定してから選択)
    @Select("SELECT player_id, game_id, user_id, name, role_id, is_alive, suspicion FROM game_players WHERE game_id = #{gameId}")
    List<GamePlayer> getGamePlayers(long gameId);

    // 参加ユーザを1件取得
    @Select("SELECT player_id, game_id, user_id, name, role_id, is_alive, suspicion FROM game_players WHERE player_id =#{playerId}")
    GamePlayer findByPlayerId(long playerId);

    // 生死常態の更新　※襲撃／処刑 (Update)
    @Update("UPDATE game_players SET is_alive = #{isAlive}, suspicion = #{suspicion} WHERE player_id = #{playerId}")
    void updateGamePlayer(GamePlayer gamePlayer);
}
