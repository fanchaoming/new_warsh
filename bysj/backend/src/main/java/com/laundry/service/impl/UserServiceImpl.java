package com.laundry.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.laundry.common.UserRole;
import com.laundry.entity.User;
import com.laundry.mapper.UserMapper;
import com.laundry.service.UserService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
//注册用户
    @Override
    public User register(String username, String password, String role, String phone) {
        //getOne()作用：在数据库里查一条符合条件的用户记录
        User existed = getOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (existed != null) {
            throw new RuntimeException("用户名已存在");
        }
        if (!UserRole.ADMIN.equals(role) && !UserRole.CUSTOMER.equals(role)) {
            //既不为管理员也不是用户角色，抛出异常
            throw new RuntimeException("角色不合法");
        }
//创建（新用户/管理员）
        User user = new User();
        user.setUsername(username);
        user.setPassword(password);
        user.setRole(role);
        user.setPhone(phone);
        user.setCreateTime(LocalDateTime.now());
        save(user);
        return user;
    }
//用户登录
    @Override
    public User login(String username, String password) {
        User user = getOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));

        if (user == null || !user.getPassword().equals(password)) {
            //若用户在数据库找不到，或者密码与对应用户对象的密码不同，抛出异常
            throw new RuntimeException("用户名或密码错误");
        }
        return user;
    }
//更新用户密码，手机号
    @Override
    public User updateProfile(Long userId, String phone, String newPassword) {
        User user = getById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        user.setPhone(phone);
        if (newPassword != null && !newPassword.trim().isEmpty()) {
            user.setPassword(newPassword);
        }
        updateById(user);
        return user;
    }
//展示用户列表
    @Override
    @Cacheable(cacheNames="Users",key="'all'")
    public List<User> listAllUsers() {
        return list(new LambdaQueryWrapper<User>().orderByDesc(User::getCreateTime));
    }
}
