package com.laundry.controller;

import com.laundry.common.ApiResponse;
import com.laundry.dto.UpdateUserProfileRequest;
import com.laundry.dto.UserProfileResponse;
import com.laundry.entity.User;
import com.laundry.security.LoginUser;
import com.laundry.security.UserContext;
import com.laundry.service.UserService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

//    查看自己账号的详情信息
    @GetMapping("/me")
    public ApiResponse<?> me() {
        LoginUser loginUser = UserContext.get();
        if (loginUser == null) {
            return ApiResponse.unauthorized("请先登录");
        }
        User user = userService.getById(loginUser.getUserId());
        if (user == null) {
            return ApiResponse.fail("用户不存在");
        }
        return ApiResponse.success(toProfile(user));
    }
//    修改账户信息接口
    @PutMapping("/me")
    @CacheEvict(cacheNames="Users",allEntries = true)
    public ApiResponse<?> updateMe(@RequestBody UpdateUserProfileRequest request) {
        LoginUser loginUser = UserContext.get();
        if (loginUser == null) {
            return ApiResponse.unauthorized("请先登录");
        }
        User user = userService.updateProfile(loginUser.getUserId(), request.getPhone(), request.getNewPassword());
        return ApiResponse.success("更新成功", toProfile(user));
    }
//    删除用户接口
    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames="Users",allEntries = true)
    public ApiResponse<?> delete_user(@PathVariable int id){
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可查看用户列表");
        }
        userService.removeById(id);
        return ApiResponse.success("删除用户成功");
    }

//查看用户列表
    @GetMapping
//    @Cacheable(cacheNames="Users",key="'all'")
    public ApiResponse<?> listUsers() {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可查看用户列表");
        }
        List<UserProfileResponse> list = userService.listAllUsers().stream().map(this::toProfile).collect(Collectors.toList());
        return ApiResponse.success(list);
    }

    private UserProfileResponse toProfile(User user) {
        UserProfileResponse profile = new UserProfileResponse();
        profile.setId(user.getId());
        profile.setUsername(user.getUsername());
        profile.setRole(user.getRole());
        profile.setPhone(user.getPhone());
        profile.setCreateTime(user.getCreateTime());
        return profile;
    }
}
