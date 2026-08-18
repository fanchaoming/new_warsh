package com.laundry.config;

import com.laundry.common.ApiResponse;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

@Aspect      // 声明这是一个切面
@Component   // 让 Spring 管理这个切面
public class GlobalConfig {
    //还是会困，困得不得了，每天都困然后回家又熬夜，第二天继续困，一直反复这样恐怕学多久也没戏吧
//那就不要一直学，而是用这个来完善项目干中学
    // @Before 表示在目标方法执行前执行
    // execution(...) 是切入点表达式，匹配 service 包下所有类的所有方法
    @Before("execution(* com.laundry.service.*.*(..))")
    public void beforeLog(JoinPoint joinPoint) {
        // JoinPoint 可以拿到当前被调用的方法信息
        String methodName = joinPoint.getSignature().getName();
        System.out.println("【前置通知】调用方法：" + methodName);
    }
//为controller包下任一返回值的方法* com.laundry.controller.*.*(..)
//*表示任意类型 controller包下的任意类的任意返回ApiResponse<?>类型的方法
    @AfterReturning(pointcut = "execution(com.laundry.common.ApiResponse com.laundry.controller.*.*(..))",returning = "result")
    public void after(JoinPoint joinPoint, ApiResponse<?> result){
        String methodName = joinPoint.getSignature().getName();
        System.out.println("方法:"+methodName+"返回对象:"+result.toString());
    }

}
