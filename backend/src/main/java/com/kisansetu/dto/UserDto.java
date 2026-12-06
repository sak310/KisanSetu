package com.kisansetu.dto;

public class UserDto {
    private Long id;
    private String username;
    private String fullName;
    private String mobile;
    private String role;

    public UserDto() {}

    public UserDto(Long id, String username, String fullName, String mobile, String role) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.mobile = mobile;
        this.role = role;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}

