package com.campus.bookmarket.dto;

import lombok.Data;

@Data
public class LoginResponse {

    private String token;
    private UserVO user;
}
