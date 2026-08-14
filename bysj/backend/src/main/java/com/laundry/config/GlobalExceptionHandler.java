package com.laundry.config;

import com.laundry.common.ApiResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
//该类就是全局异常处理
@RestControllerAdvice//这是一个组合注解，等价于：@ControllerAdvice + @ResponseBody
//@RestControllerAdvice注解作用：
// 只要任何一个带有`@RestController`的类（或普通`@Controller`）抛出异常，就会被对应`@ExceptionHandler`方法拦截
// @ResponseBody可以将Java对象转换为json格式再返回给前端
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
//@ExceptionHandler注解作用：
//标注在方法上，声明该方法能够处理 指定类型的异常。当Controller抛出匹配的异常时，这个方法就会被触发。
//用法：
//### 匹配规则
//可以声明一个或多个异常类，如 `@ExceptionHandler({A.class, B.class})`。
//方法参数中可以声明接收的异常对象，还可以有`HttpServletRequest`、`HttpServletResponse`等。
//匹配遵循 “最具体优先” ：如果同时有捕获`Exception.class`和`RuntimeException.class`的方法，
//抛出一个`RuntimeException`，会优先进入`handleRuntimeException`，而不是`handleException`。

//然后直接在service层里面直接抛出异常就好了,例如:
//if (order == null) {
//    throw new RuntimeException("订单不存在");
//}    
    public ApiResponse<Void> handleValidException(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldError() != null
                ? e.getBindingResult().getFieldError().getDefaultMessage()
                : "参数校验失败";
        return ApiResponse.fail(msg);
    }

    @ExceptionHandler(RuntimeException.class)
    public ApiResponse<Void> handleRuntimeException(RuntimeException e) {
        return ApiResponse.fail(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception e) {
        return ApiResponse.fail("服务器异常: " + e.getMessage());
    }
}
