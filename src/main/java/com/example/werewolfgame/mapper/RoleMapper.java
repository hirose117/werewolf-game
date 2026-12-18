package com.example.werewolfgame.mapper;

import com.example.werewolfgame.dto.Role;
import org.apache.ibatis.annotations.*;

import java.util.List;

// 役職データの取得
@Mapper
public interface RoleMapper {
    // 役職定義
    @Select("SELECT role_id, role_name, team, description FROM roles WHERE role_name = #{roleName}")
    Role getRoleByName(@Param("roleName") String roleName);

    // 役職追加
    @Insert("INSERT INTO roles(role_name, team, description) VALUES (#{roleName}, #{team}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "roleId")
    void addRole(Role role);

    // 全件取得
    @Select("SELECT role_id, role_name, team, description FROM roles ORDER BY role_id DESC")
    List<Role> findAllRoles();

    // 1件取得（roleId指定による）
    @Select("SELECT role_id, role_name, team, description FROM roles WHERE role_id = #{roleId}")
    Role findById(long id);
}
