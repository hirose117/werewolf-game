package com.example.werewolfgame.dto;

import lombok.Data;

@Data
public class Role {
    private long roleId;
    private String roleName;    // 役職名
    private String team;        // 村人or人狼side？
    private String description; // 役職の説明
}
