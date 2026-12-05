package com.example.werewolfgame.repository;

import com.example.werewolfgame.dto.User;
import com.example.werewolfgame.mapper.UserMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final UserMapper userMapper;

    public UserRepository(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    // ユーザープリセット
    public User selectUserByUsername(String userName) {
        return userMapper.selectUserByUsername(userName);
    }

    // ユーザー追加
    public void insertUser(User user) {
        userMapper.insertUser(user);
    }
}
