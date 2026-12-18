package com.example.werewolfgame.repository;

import com.example.werewolfgame.dto.Role;
import com.example.werewolfgame.mapper.RoleMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RoleRepository {
    private final RoleMapper roleMapper;

    public RoleRepository(RoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    // 役職プリセット
    public Role getRoleByName(String roleName) {
        return roleMapper.getRoleByName(roleName);
    }

    // 役職追加
    public void addRole(Role role) {
        roleMapper.addRole(role);
    }

    // 全件取得
    public List<Role> findAllRoles() {
        return roleMapper.findAllRoles();
    }

    // 1件取得
    public Role findById(long id){
        return roleMapper.findById(id);
    }
}
