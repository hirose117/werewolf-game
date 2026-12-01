package com.example.werewolfgame.mapper;

import com.example.werewolfgame.dto.GamePlayer;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;

@Mapper
public interface GamePlayerMapper {
    // プレイヤーの追加
    @Insert("INSERT INTO game_players(game_id, user_id, name, role, is_alive, suspicion) VALUES (#{gameId}, #{userId}, #{name}, #{role}, #{isAlive}, #{suspicion})")
    @Options(useGeneratedKeys = true, keyProperty = "playerId")
    void insertGamePlayer(GamePlayer gamePlayer);

    //
}
