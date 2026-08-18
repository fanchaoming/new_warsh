package com.laundry.controller;

import com.laundry.common.ApiResponse;
import com.laundry.dto.LoginRequest;
import com.laundry.dto.LoginResponse;
import com.laundry.dto.RegisterRequest;
import com.laundry.entity.User;
import com.laundry.security.JwtUtil;
import com.laundry.service.UserService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
//我知道这个userService是接口UserService实现类UserServiceImpl的实例化对象，
//接口有实现类就可以用接口来创建对象吗，还是说这里是依赖注入的固定写法
//我忘记了好多，只记得接口的实现类要重写接口的所有抽象方法，都忘记接口有什么用了，
//似乎是用接口创建对象可以实现多态，就是根据参数的不同还是什么的调用同一个方法名实现不同的效果，教我
//接口作用① 声明"有什么能力"（契约）；② 作为多态的类型（装任意实现类）；③ 让调用方不依赖具体实现（面向接口编程）
//这样解释很模糊，接口哪里就声明有什么能力了，而且声明能力普通类也可以做到啊，
//还有作为多态的类型是什么意思，装任意实现类又有什么作用呢？还有你让调用方法不依赖具体实现什么意思，不用实现就能调用方法？想实现接口不是要实现其全部抽象方法吗？什么叫不依赖具体实现，不实现怎么用

    private final UserService userService;
    private final JwtUtil jwtUtil;

    public AuthController(UserService userService, JwtUtil jwtUtil) {
        this.userService = userService;
        this.jwtUtil = jwtUtil;
    }

//    注册用户接口
    @PostMapping("/register")
    @CacheEvict(cacheNames="Users",allEntries = true)
    public ApiResponse<Void> register(@Validated @RequestBody RegisterRequest request) {
        userService.register(request.getUsername(), request.getPassword(), request.getRole(), request.getPhone());
        return ApiResponse.success("注册成功", null);
    }
//登录接口
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Validated @RequestBody LoginRequest request) {
//      调用登录业务逻辑，若输入用户正确，返回该用户对象
        User user = userService.login(request.getUsername(), request.getPassword());//
//      生成token
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        System.out.println("##########################################");
        System.out.println(token);
        System.out.println("##########################################");
//      创建返回对象，创建
        LoginResponse response = new LoginResponse(token, user.getId(), user.getUsername(), user.getRole());
        return ApiResponse.success(response);
    }
}//

