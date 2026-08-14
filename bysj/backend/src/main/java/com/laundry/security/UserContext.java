package com.laundry.security;

import com.laundry.common.UserRole;
//该类用于存储当前登录用户信息
public final class UserContext {
    private static final ThreadLocal<LoginUser> LOCAL = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser loginUser) {
        LOCAL.set(loginUser);
    }

    public static LoginUser get() {
        return LOCAL.get();
    }

    public static void clear() {
        LOCAL.remove();
    }

    //当前用户是否为管理员（未登录时返回 false，不会 NPE）
    public static boolean isAdmin() {
        LoginUser loginUser = get();
        return loginUser != null && UserRole.ADMIN.equals(loginUser.getRole());
    }

    //当前用户是否为顾客
    public static boolean isCustomer() {
        LoginUser loginUser = get();
        return loginUser != null && UserRole.CUSTOMER.equals(loginUser.getRole());
    }
}

//你的理解**完全正确**，而且你已经把这条链路的骨架看对了。我帮你把这个骨架补上几个重要的细节。
//
//## 你的理解，逐句确认
//
//> 一个请求进来，先到拦截器这里，验一下，过了 set 存进 UserContext，请求过程中要用当前用户信息就 get，
// 请求结束后 clear 掉用户信息
//
//对，就是这个流程。**一个请求 = 一次 preHandle + 一次 Controller + 一次 afterCompletion**。
//
//## `afterCompletion` 什么时候被调用？——准确地说
//
//它不是"请求结束"那一瞬间，而是 **Controller 方法返回、响应写完**之后，Spring 调用的。顺序是这样：
//
//```
//请求进来
//  → preHandle  （验卡、set 存用户）
//  → Controller （get 取用户，正常干活）
//  → 响应生成完
//  → afterCompletion（clear 清理）
//```
//
//关键点：**afterCompletion 是"请求收尾"的地方**，它保证收尾一定执行。
//
//## 三个容易忽略的细节
//
//**1. Controller 抛异常了，afterCompletion 照样会执行**
//
//注意它的参数：
//
//```java
//afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex)
//```
//
//那个 `Exception ex` 就是给"Controller 出错了"用的。如果 Controller 里抛了异常（比如 service 层"用户名已存在"），
// 被全局异常处理器接住、响应返回之后，**afterCompletion 依然会被调用**。
//
//这恰恰是 `clear()` 放在这里的原因：**收尾必须放在"无论成功失败都会执行"的地方**。如果你把 clear() 写在 Controller 里，
// 一旦 Controller 中途抛异常，clear() 就跳过了——ThreadLocal 里残留用户信息，下个请求就可能串号。放在 afterCompletion 里，
// 异常也绕不开它。
//
//**2. preHandle 返回 false 时，afterCompletion 不会执行**
//
//比如没带 token，preHandle 里 `return false` 把请求拦下了——这时 afterCompletion **不会被调用**。
//
//不过本项目里这正好无所谓：因为 `set()` 只发生在**验证通过之后**，验证失败时压根没存东西，没存东西自然也不用 clear。
// 只有"存了"的请求，才会走到 afterCompletion 去 clear。逻辑是自洽的。
//
//**3. 如果有多个拦截器，afterCompletion 按注册的倒序执行**
//
//Spring MVC 支持注册多个拦截器（本项目只有一个）。多个时：preHandle 按注册顺序执行
// ，afterCompletion 按**倒序**执行（先注册的后收尾）。单个拦截器时不存在这个问题，了解一下即可。
//
//## 总结成一句话
//
//**你的理解对：preHandle 进、Controller 干、afterCompletion 收。
// ** 补上的细节是：afterCompletion 在响应写完后调用、**即使出错也会被调用**（所以 clear 放这里最安全），
// 只有 preHandle 拒绝请求时才不调用（但那种情况本来也没存东西）。
//#############################################################
//核心答案先说：**`Exception ex` 这个参数本身并没有"让 afterCompletion 一定执行"的功能**——它是结果，
// 不是原因。让 afterCompletion 一定执行的，是 Spring MVC 框架固定的执行流程。
// 这个参数只是框架"顺便把异常对象递给你看"的传话工具。
//
//## 打个比方
//
//把 afterCompletion 想成一个**信箱**：
//
//- 框架规定：请求处理完后，**不管成功还是出错，都会走到这个信箱**（这是流程，写死的）；
//- `Exception ex` 参数只是信箱里的**一封信**：请求出错了，信里就装着那个异常；请求没出错，信是空的（`ex` 为 `null`）。
//
//所以即使**删掉 `Exception ex` 参数**，afterCompletion 在出错时照样会被调用——因为决定权在框架的流程，不在参数。
//
//## 那到底是什么保证了"出错也执行"？
//
//看 Spring MVC（DispatcherServlet）内部的处理逻辑，它大致是这样的：
//
//```java
/// / 伪代码：Spring MVC 处理一个请求的流程
//try {
//    handlerAdapter.handle(...);   // 调用 Controller 方法（可能抛异常）
//} finally {                        // ← 关键在这里
//    triggerAfterCompletion(...);   // 不管上面成没成功，都会走到这里
//}
//```
//
//它把"调用 Controller"和"执行 afterCompletion"放在了类似 **try-finally** 的结构里。
// 你学 Java 应该知道 finally 的特性：**不管 try 里是正常结束还是抛了异常，
// finally 里的代码都一定会执行**。afterCompletion 就是这么个位置——它是请求的"收尾动作"，框架保证收尾一定执行。
//
//（补充：唯一不执行的情况是 preHandle 返回 false——请求根本没进 Controller，也就没有"处理完"这一说，之前讲过的。）
//
//## 那加这个参数到底有什么用？
//
//用处是：**当你想在收尾时知道"刚才出错了没有、错在哪"**，就有了这个参数。
//
//比如你可以在 clear 之前打日志：
//
//```java
//@Override
//public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
//    if (ex != null) {
//        log.info("请求出错：{}", ex.getMessage());   // 出错时 ex 有值
//    }
//    UserContext.clear();                              // 不管有没有错，都要清理
//}
//```
//
//`ex` 就是框架把异常"递"给你看的一个入口：正常时是 `null`，出错时是这个异常对象。
// 你项目里的代码没用到它（直接忽略了），这很正常——因为 `UserContext.clear()` 不需要知道错误详情，它只需要"无论成败都执行"。
//
//## 一句话总结
//
//- **加参数 ≠ 保证执行**。保证执行的是框架的 try-finally 式流程；
//- `Exception ex` 只是框架"顺便给你递消息"的传话工具：出错时里面装着异常，正常时是 `null`；
//- 你项目用它做清理工作，正因为这个位置"出错也执行"，清理放这里才最安全——就像变量声明的 `finally` 块一样，是最稳的收尾位置。