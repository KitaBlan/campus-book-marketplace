package com.campusbook.service;

import com.campusbook.dto.LoginDTO;
import com.campusbook.dto.RegisterDTO;
import com.campusbook.entity.User;
import com.campusbook.vo.UserVO;

import java.util.Map;

public interface UserService {
    UserVO register(RegisterDTO dto);
    Map<String, Object> login(LoginDTO dto);
    UserVO getProfile(Long userId);
    UserVO updateProfile(Long userId, User updateData);
    void changePassword(Long userId, String oldPwd, String newPwd);
}
