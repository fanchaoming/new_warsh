package com.laundry.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundry.common.ApiResponse;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
//这个类就是用来拦截请求的，判断请求携带的token是否有问题（token修改，为空之类的问题），
//若没有问题将token反序列化得到用户信息存入UserContext里
//若有问题就直接手动返回异常给前端而不是用全局异常处理，
//然后就是只要判断token没有问题return true了之后就无论是抛出异常还是正常controller返回都会clear
@Component
//这里是
public class JwtInterceptor implements HandlerInterceptor {
//声明属性
//    这里用来验证token
    private final JwtUtil jwtUtil;
//    这里用于把对象变成json格式
    private final ObjectMapper objectMapper;
//依赖注入
    public JwtInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }
//`implements HandlerInterceptor`：`HandlerInterceptor` 是 Spring MVC 提供的一个"接口"，
//里面规定了两个方法：`preHandle`（处理前）和 `afterCompletion`（结束后）。你实现了这个接口，
//Spring 就会**自动**在每个请求的前后调用你的方法——不用你自己写"什么时候调用我"。
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //`request.getRequestURI()`：拿到请求的地址，比如 `/api/auth/login`；
        String uri = request.getRequestURI();

        //`/api/auth` 开头的：**登录、注册接口**。这种人本来就没登录，你不能拦着他们登录，所以直接放行；
        //`OPTIONS`：浏览器发跨域请求前的"试探性请求"，也不拦。
        if (uri.startsWith("/api/auth") || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        //前端每次请求都会带一个请求头：`Authorization: Bearer <token>`；
        //`request.getHeader("Authorization")`：把这个请求头拿出来；
        String authHeader = request.getHeader("Authorization");


        //如果**没有这个头**，或者**不是以 `Bearer ` 开头** → 说明请求有问题
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(response, "未登录或token缺失");
            return false;
        }

        try {
            String token = authHeader.substring(7);// 去掉开头的 "Bearer "，7 个字符
            Claims claims = jwtUtil.parseToken(token);// 验卡：签名对不对、过期没有
            UserContext.set(LoginUser.fromClaims(claims));// 验过了 → 把卡上的用户信息存起来
            return true;                                 // 放行，进入 Controller
        } catch (Exception e) {
            writeUnauthorized(response, "token无效或已过期");
            return false;
        }
    }
//
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
//    什么时候会调用这个，是一次请求结束吗？想一下，一个请求进来，先到拦截器这里，验一下，过了set存进UserContext，请求过程中如果要用
//    当前用户信息就get然后请求结束了就clear掉用户信息
//    结论：是的，当controller返回答案给前端或者进controller层后报错的时候就会执行，而且是一定执行，只要preHandle放行了(return了true,set了UserContext)就一定会执行该代码

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(401);
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.unauthorized(message)));
    }
}
//好，就只讲 `JwtInterceptor` 这一个类，一次只拆一点。
//
//## 先记住一句话
//
//**这个类是一个"关卡"：每个请求进入 Controller 之前，Spring 都会先让它过这一关。**
//过得了 → 放行（请求继续走到 Controller）；过不了 → 挡回去（返回 401，请求到此结束）。
//
//---
//
//## 第一点：类是怎么声明的
//
//```java
//@Component
//public class JwtInterceptor implements HandlerInterceptor {
//```
//
//- `implements HandlerInterceptor`：`HandlerInterceptor` 是 Spring MVC 提供的一个"接口"，里面规定了两个方法：`preHandle`（处理前）和 `afterCompletion`（结束后）。你实现了这个接口，Spring 就会**自动**在每个请求的前后调用你的方法——不用你自己写"什么时候调用我"。
//- `@Component`：告诉 Spring"这个类由你管理、你来创建"。
//
//---
//
//## 第二点：它需要两个"工具"（构造器）
//
//```java
//private final JwtUtil jwtUtil;          // 工具①：验卡（验证 token）
//private final ObjectMapper objectMapper;// 工具②：把对象变成 JSON（用来给前端写错误信息）
//
//public JwtInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
//    this.jwtUtil = jwtUtil;
//    this.objectMapper = objectMapper;
//}
//```
//
//就记住两件事：
//1. 这个类要干活，需要**两个现成的工具**，Spring 会自动把这两个工具传进来（这就是之前说的"依赖注入"，现在不用深究）；
//2. `jwtUtil` 是**上一个类讲过的验卡工具**——`parseToken` 就是它提供的。
//
//---
//
//## 第三点：核心逻辑 `preHandle`（请求进来时执行）
//
//这个方法整个流程就是**三步**：
//
//### 第 1 步：白名单，直接放行
//
//```java
//String uri = request.getRequestURI();
//if (uri.startsWith("/api/auth") || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
//    return true;
//}
//```
//
//- `request.getRequestURI()`：拿到请求的地址，比如 `/api/auth/login`；
//- `/api/auth` 开头的：**登录、注册接口**。这种人本来就没登录，你不能拦着他们登录，所以直接放行；
//- `OPTIONS`：浏览器发跨域请求前的"试探性请求"，也不拦。
//
//### 第 2 步：检查请求头里有没有卡
//
//```java
//String authHeader = request.getHeader("Authorization");
//if (authHeader == null || !authHeader.startsWith("Bearer ")) {
//    writeUnauthorized(response, "未登录或token缺失");
//    return false;
//}
//```
//
//- 前端每次请求都会带一个请求头：`Authorization: Bearer <token>`；
//- `request.getHeader("Authorization")`：把这个请求头拿出来；
//- 如果**没有这个头**，或者**不是以 `Bearer ` 开头** → 说明没带卡 → 调 `writeUnauthorized` 返回 401 → `return false` 把请求挡下。
//
//### 第 3 步：验卡，验过就放行
//
//```java
//try {
//    String token = authHeader.substring(7);              // 去掉开头的 "Bearer "，7 个字符
//    Claims claims = jwtUtil.parseToken(token);           // 验卡：签名对不对、过期没有
//    UserContext.set(LoginUser.fromClaims(claims));       // 验过了 → 把卡上的用户信息存起来
//    return true;                                         // 放行，进入 Controller
//} catch (Exception e) {
//    writeUnauthorized(response, "token无效或已过期");
//    return false;                                        // 任何一步出错，都当无效卡
//}
//```
//
//- `substring(7)`：`"Bearer "` 正好 7 个字符，去掉它，剩下来的才是真正的 token；
//- `jwtUtil.parseToken(token)`：**核心一步**。验签名（有没有被改过）、查过期（过期没有），不合格会直接抛异常；
//- 验过了：`UserContext.set(...)` 把用户信息**存起来**（存哪、怎么存——以后讲到 `UserContext` 再说，现在只记住"存起来了"就行）；
//- `return true`：**放行**。
//
//> 💡 `return true` 就是"放行"，`return false` 就是"拦下"——整个类最重要的就是这两个返回值。
//
//---
//
//## 第四点：请求结束后 `afterCompletion`
//
//```java
//@Override
//public void afterCompletion(...) {
//    UserContext.clear();
//}
//```
//
//请求**处理完**之后，Spring 会再自动调用一次这个方法。`UserContext.clear()` 就是把刚才存起来的用户信息**清掉**，给下一个请求腾地方。现在记住"用完清理"这一句就够了。
//
//---
//
//## 第五点：`writeUnauthorized` —— 写错误信息的小帮手
//
//```java
//private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
//    response.setContentType("application/json;charset=UTF-8");
//    response.setStatus(401);
//    response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.unauthorized(message)));
//}
//```
//
//它不是 Spring 调用的，是**我们自己在上面的代码里调用的**（两处 `return false` 之前都调了它）。
// 作用就一个：**告诉前端"你没通过，原因是……"**，并返回 401 状态码。比如"未登录或token缺失"。
//
//---
//
//## 串起来：一次请求在这个类里走的路
//
//```
//请求来了
//  ↓
//地址是 /api/auth？  → 是 → return true，放行
//  ↓ 不是
//带了 "Authorization: Bearer xxx" 头吗？  → 没有 → 写 401，return false
//  ↓ 带了
//取出 token → parseToken 验卡
//  ├─ 卡坏了/过期了 → 写 401，return false
//  └─ 卡没问题 → 存用户信息 → return true，放行进入 Controller
//```
//
//---
//
//**记不住的就背这一句**：**没带卡 → 401；带了好卡 → 存信息、放行；卡有问题 → 401。**
//
//今天就学这一个类。能讲出"它做哪三步、return true 和 false 各是什么意思"就算过关了。
// 下次接着学 `JwtUtil`（验卡工具里面长什么样）。
//################################################################
//你这句"一般异常处理不是这样吧"问到点子上了——**因为它确实不是"一般异常处理"，它是"手写 HTTP 响应"**。
// 这两条路在你项目里都存在，用途不同。我拆开讲。
//
//## 先看这三行在干什么
//
//它做的事，翻译成人话就是：**"我亲手做一个完整的 HTTP 响应，直接丢给浏览器"**。
// 一个 HTTP 响应由三部分组成：状态码 + 头部 + 身体（body）。这三行正好一一对应：
//
//```java
//response.setContentType("application/json;charset=UTF-8");   // ① 头部：告诉浏览器"我要发的是 JSON，UTF-8 编码"
//response.setStatus(401);                                     // ② 状态码：401（未授权）
//response.getWriter().write(objectMapper.writeValueAsString(  // ③ 身体：把对象变成 JSON 文本写进去
//        ApiResponse.unauthorized(message)));
//```
//
//**① `setContentType`**——给响应盖个章："内容是 JSON，中文用 UTF-8 解码"。没有这行，浏览器会当纯文本或乱码。
//**② `setStatus(401)`**——这行最容易被忽略但最重要。它决定了前端 axios 的
// `error.response.status === 401` 能不能命中。如果只写 body 不设状态码，
// 响应默认是 **200（成功）**，前端会一脸懵：明明没登录，怎么还是成功？
//**③ `getWriter().write(...)`**——分三步看：
//- `ApiResponse.unauthorized(message)` → 构造一个 Java 对象：`{code:401, message:"token无效或已过期", data:null}`
//- `objectMapper.writeValueAsString(...)` → 把这个对象**变成 JSON 字符串**：`{"code":401,"message":"token无效或已过期","data":null}`
//- `response.getWriter().write(...)` → 把这个字符串**写进响应的身体**里，随响应发给浏览器
//
//三行合起来，浏览器收到的就是：
//
//```
//HTTP/1.1 401
//Content-Type: application/json;charset=UTF-8
//
//{"code":401,"message":"token无效或已过期","data":null}
//```
//
//这就是一个**完完整整的 HTTP 响应**——不用 Spring 帮忙，手搓的。
//
//---
//
//## 那"一般异常处理"是什么样的？——你项目里确实有
//
//你项目 `config` 包里有个 `GlobalExceptionHandler`，它管的是**另一种场景**：
//
//```java
/// / Controller 里的写法：只管抛，不管怎么写响应
//@PostMapping("/register")
//public ApiResponse<Void> register(...) {
//    userService.register(...);   // 里面可能 throw new RuntimeException("用户名已存在")
//    ...
//}
//```
//
//服务层抛异常 → Spring 在**底层自动接住** → 交给 `GlobalExceptionHandler`
// （用 `@RestControllerAdvice` + `@ExceptionHandler` 标注的方法）→ 由它统一决定"返回什么状态码、什么 JSON"。
// **Controller 自己一行响应代码都不用写**——这就是你印象里的"一般异常处理"。
//
//---
//
//## 那拦截器为什么不能这样？——因为它不在 Controller 的那条路上
//
//关键区别在这：
//
//| | Controller 里 | 拦截器里（我们现在看的这段） |
//|---|---|---|
//| 谁帮你写响应 | Spring 的全局异常处理器兜底 | **没人兜底，必须自己写** |
//| 你的职责 | 抛异常就行 | 返回 `true`/`false` 做决定 |
//
//`preHandle` 的规矩是：**你 `return false` 拦下请求，Spring 就认为"你自己已经把响应处理好了"，
// 它一个字都不会帮你写**。如果你 return false 却什么都不写，前端会收到一个**空的 200 响应**——没状态码、没错误信息，
// 等于被拦了却不知道发生了什么。
//
//那"不 return false，改成 throw 一个异常，让全局处理器接"行不行？**技术上能，但不推荐**，因为：
//1. 全局处理器接住后，默认给的错误信息、日志堆栈是针对业务异常的，401 这种"不是错、只是没登录"的场景混进去不干净；
//2. 全局处理器写出来的状态码通常不是 401，前端判断逻辑对不上；
//3. 拦截器是**入口关卡**，它比 Controller 更底层，手写响应是这个场景下的**标准做法**——几乎每个真实项目里，
// 过滤器/拦截器验登录失败都是这么写的。
//
//---
//
//## 一句话总结
//
//- **Controller 里**：抛异常，让 `GlobalExceptionHandler` 统一处理——那是"业务出错"时的路；
//- **拦截器里**：`return false` 时没人帮你，必须亲手写状态码 + 头部 + JSON body——那是"身份不过关"时的路，
// 三行代码就是"手搓一个完整的 401 响应"。
//
//你能看出"这不像一般异常处理"，说明你已经在用"谁负责写响应"的眼光看代码了——这其实是个很高级的观察角度。

//################################################
//不是的，这里有个关键区别：**拦截 ≠ 拒绝，检查 ≠ 手动写响应。**
//
//拦截器是**每个请求都会过一遍**（检查），但**只有在"验证失败"的时候才会手动写 401**
// 。验证通过时，它一个字节都不写，直接放行，后面的响应完全由 Controller 正常生成。
//
//## 看代码，手动写响应只出现在两个分支
//
//```java
//public boolean preHandle(...) {
//    // ① 白名单 → return true，什么都不写
//    if (uri.startsWith("/api/auth") || OPTIONS) {
//        return true;
//    }
//
//    // ② 没带卡 → 手动写 401，return false
//    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
//        writeUnauthorized(response, "未登录或token缺失");   // ← 手动写的场景之一
//        return false;
//    }
//
//    try {
//        ...
//        UserContext.set(...);
//        return true;                     // ← 验证通过：不写任何东西，直接放行
//    } catch (Exception e) {
//        writeUnauthorized(response, "token无效或已过期");   // ← 手动写的场景之二
//        return false;
//    }
//}
//```
//
//手动写 `writeUnauthorized` 的，全类只有**两处**，都在"**失败分支**"里：
//- 没带卡；
//- 卡无效/过期。
//
//而**验证通过**的请求（也就是绝大多数请求），拦截器走的是 `return true`——它**什么都不写**，
// 请求照常进入 Controller，由 Controller 返回 `ApiResponse.success(...)`，
// Spring 自动帮你序列化成 JSON。这条是**正常路径**，跟手动写响应一点关系都没有。
//
//## 打个比方
//
//拦截器是"保安验卡"：
//
//- 验卡通过 → 保安什么也不说，让你进去，里面的服务员（Controller）正常接待你、正常给你上菜（生成响应）；
//- 只有**验卡失败**（没带卡/卡坏了）→ 保安才拦下你、亲手给你开一张罚单（手动写 401）。
//
//所以不是"所有请求都被手动写异常返回"——而是**所有请求都被检查**，但**只有失败的那些**才会收到拦截器手写的 401。
// 一个正常登录的用户，从登录到浏览全站，可能一次 `writeUnauthorized` 都碰不到。
//
//## 顺带回答你可能的潜台词："那 Controller 的响应是谁写的？"
//
//正常路径下：Controller 里 `return ApiResponse.success(...)` 返回一个 Java 对象，
// **Spring 的 Jackson 自动把它变成 JSON** 发回给前端——这就是"一般异常处理/正常响应"那套，
// 你熟悉的流程。拦截器手写的 401 只是**失败时的一个特例**，因为它 `return false` 之后 Spring 就不管了，
// 所以它必须自己把响应写完。
//
//一句话总结：**检查人人过，罚单只给违规的人开。**