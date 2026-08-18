package com.laundry;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.CrossOrigin;

@SpringBootApplication
public class LaundryApplication {
    public static void main(String[] args) {
        SpringApplication.run(LaundryApplication.class, args);
    }
}
//先看aop切面编程，自己动手试一下，体验一下，然后再去看项目里的实际用法
//然后就是redis缓存，还是说其他的东西呢，全局异常处理再看一遍，mybatis-plus还有xml写法
//还有sa-token，看看能不能直接看懂项目里的用法，能的话就不用自己去一节一节地去学，不能就要
//自定义日志注解
