package com.example.werewolfgame.mapper;

import com.example.werewolfgame.dto.Game;
import org.apache.ibatis.annotations.*;

// ゲーム部屋の登録・更新
@Mapper
public interface GameMapper {
    // 新しいゲームの作成 (Create)
    @Insert("INSERT INTO games(user_id, day, status, meeting_turn, result) VALUES (#{userId}, #{day}, #{status}, #{meetingTurn}, #{result})")
    @Options(useGeneratedKeys = true, keyProperty = "gameId")  // 自動採番されたIDを取得
    void insertGame(Game game);

    // ゲーム情報の取得 (Read)
    @Select("SELECT game_id, user_id, day, status, meeting_turn, result FROM games WHERE game_id = #{gameId}")
    Game selectGameByGameId(long gameId);

    // 更新状態の更新 (Update)
    @Update("UPDATE games SET day = #{day}, status = #{status}, meeting_turn = #{meetingTurn}, result = #{result} WHERE game_id = #{gameId}")
    void updateGame(Game game);
}
