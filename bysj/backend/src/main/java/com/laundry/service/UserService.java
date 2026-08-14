package com.laundry.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.laundry.entity.User;

import java.util.List;

public interface UserService extends IService<User> {
    User register(String username, String password, String role, String phone);

    User login(String username, String password);

    User updateProfile(Long userId, String phone, String newPassword);

    List<User> listAllUsers();
}
