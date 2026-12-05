package com.example.werewolfgame.repository;

import com.example.werewolfgame.mapper.RoleMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RoleRepository {
    private final RoleMapper roleMapper;

    public RoleRepository(RoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }
}
