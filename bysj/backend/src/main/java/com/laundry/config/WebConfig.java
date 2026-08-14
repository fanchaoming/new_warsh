package com.laundry.config;

import com.laundry.security.JwtInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
//依赖注入拦截器
    public WebConfig(JwtInterceptor jwtInterceptor) {
        this.jwtInterceptor = jwtInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {//注册拦截器，规定/api/**请求就会先进注册的拦截器
        registry.addInterceptor(jwtInterceptor) // 把拦截器登记进"拦截器注册表"
                .addPathPatterns("/api/**");    // 并声明：它只管 /api/ 开头的请求
    }
//新建一个拦截器，虽然不知道怎么建


    //`addCorsMappings` = **给后端开跨域的白名单**。前后端端口不同 → 浏览器默认拦截 →
    // 这段配置在响应头盖"允许章" → 5173 的前端才能正常调到 8080 的后端。
    // 它跟你学的 token、拦截器没冲突，反而是配合关系：**CORS 解决"能不能连"，拦截器解决"连上了是谁"**。
    @Override
    public void addCorsMappings(CorsRegistry registry) {//一般跨域是不能连接的，这是指定哪些跨域前端地址可以访问后端端口（8080）的哪些接口（/**）的
        registry.addMapping("/**")  // 对后端所有接口生效
                .allowedOriginPatterns(         // 允许这些"来源"（前端地址）访问
                        "http://localhost:5173",
                        "http://localhost:5174",
                        "http://localhost:5175",
                        "http://127.0.0.1:5173",
                        "http://127.0.0.1:5174",
                        "http://127.0.0.1:5175"
                )
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")// 允许的请求方式
                .allowedHeaders("*")// 允许带任何请求头（比如 Authorization）
                .allowCredentials(true);// 允许携带凭证（cookie、token 等）
    }
}
//两个问题都很好，分开答。先答"为什么拦截器不走全局异常处理"，再答"JwtInterceptor 到底在哪被调用的"。
//
//## 一、为什么拦截器不触发全局异常处理？
//
//**最直接的原因：这段代码里根本"没有异常"发生。**
//
//看 `JwtInterceptor` 的写法——它把异常**自己吞掉了**：
//
//```java
//try {
//    Claims claims = jwtUtil.parseToken(token);   // 这里可能抛异常（卡坏了/过期）
//    UserContext.set(...);
//    return true;
//} catch (Exception e) {                           // ← 异常在这里就被接住了
//    writeUnauthorized(response, "token无效或已过期");  // ← 自己写响应
//    return false;
//}
//```
//
//全局异常处理器触发的前提是：**有异常逃出你的代码、落到 Spring 手里**。而这里 `parseToken` 一抛异常，立刻被 `catch` 接住，就地写响应返回。异常从头到尾没离开过拦截器，Spring 根本不知道发生过异常——自然也不会找全局处理器。
//
//**再往深一层：就算你不 catch，把异常抛出去，全局处理器也"管得不太对"。** 因为两条路不是平级的，是**两个不同阶段**：
//
//```
//请求进来
//  → [Filter 过滤器]         ← 更底层，异常连 Spring 都够不着
//  → DispatcherServlet（Spring 的入口）
//      → 组装"拦截器链 + Controller"
//      → 拦截器 preHandle      ← 拦截器在这里，是"进门前"
//      → Controller 方法       ← 全局异常处理主要管这里，是"进门后"
//```
//
//`@RestControllerAdvice`（你项目里的 `GlobalExceptionHandler`）是 Spring 用 `HandlerExceptionResolver` 机制实现的，
// **它服务的对象是"调用 Controller 时抛出的异常"**——比如 service 层 `throw new RuntimeException("用户名已存在")`。
// Controller 是"进门的客人"，异常处理器是"门内负责兜底的人"。
//
//拦截器是**门卫**，职责是"能不能让这个人进门"。门卫自己把违规的人处理掉（写 401）是最干净的做法，因为：
//
//1. **401 不是"程序出错"，是预期状态**——"没登录"和"数据库连不上"完全是两回事，不该混进业务异常处理里；
//2. 全局处理器默认写的是 500 那种"服务器内部错误"的路子，状态码不对，前端 `error.response.status === 401` 的判断就废了；
//3. 拦截器 `return false` 之后 Spring 就不再管这个请求了，
// 所以它必须**自己把响应写完**（这就是你上一轮问的那三行代码存在的原因）。
//
//## 二、JwtInterceptor 在哪被调用的？——你猜对了，就在 WebConfig
//
//你猜得完全正确：**它就是在 `WebConfig.addInterceptors` 里注册的**。但要注意：这里不是"调用"，是**登记**。
// 整个机制是"注册制"——你登记一次，框架之后**自动调用**，全项目找不到一行 `jwtInterceptor.preHandle(...)` 的手写调用。
//
//```java
//@Configuration
//public class WebConfig implements WebMvcConfigurer {
//
//    private final JwtInterceptor jwtInterceptor;   // 依赖注入，Spring 把现成的拦截器传进来
//
//    @Override
//    public void addInterceptors(InterceptorRegistry registry) {
//        registry.addInterceptor(jwtInterceptor)    // 把拦截器登记进"拦截器注册表"
//                .addPathPatterns("/api/**");       // 并声明：它只管 /api/ 开头的请求
//    }
//}
//```
//
//**为什么这么写就能生效？** 因为 `WebMvcConfigurer` 是 Spring MVC 留给开发者的"扩展点接口"。
// Spring Boot 启动时**自动发现**所有实现了它的类，把你 override 的方法（`addInterceptors`、`addCorsMappings`）
// 在启动阶段执行一遍，把拦截器收进注册表。
//
//**Spring MVC 内部是怎么用这张注册表的？** 每次请求到来时：
//
//```
//浏览器发 GET /api/users/me
//  → DispatcherServlet 收到
//  → 问 HandlerMapping："这个 URL 对应哪个 Controller 方法？"
//  → HandlerMapping 查注册表，组装出一条"执行链"：
//        [JwtInterceptor → UserController.me()]
//  → 先走链上所有拦截器的 preHandle（按注册顺序）
//        ├─ 有个拦截器 return false？→ 停，请求到此为止
//        └─ 全部 return true？→ 继续
//  → 调用 Controller 方法
//  → 请求结束，倒序走所有拦截器的 afterCompletion（所以 UserContext.clear() 才放在那）
//```
//
//所以整条链的"调用关系"是：**你注册 → DispatcherServlet 查注册表 → 自动调用**。
// 你永远不需要自己调 `preHandle`——只要登记了、请求匹配 `/api/**`，Spring 每次都会自动拦一下。
//
//一句话总结两问：**拦截器不走全局异常处理，是因为它把失败在自己家门口处理掉了（401 是门卫该管的，不是门内兜底该管的）；
// 而它之所以能被自动调用，是因为 WebConfig 把它登记进了 Spring MVC 的拦截器注册表，
// DispatcherServlet 每次请求都会按注册表自动执行它。**
//###########################################################
//这个问题问得好，而且它跟你之前学的 `JwtInterceptor` 里的 `OPTIONS` 白名单**正好是连着的
// **——讲完你就明白了为什么拦截器要放行 OPTIONS。
//
//## 一句话：这段配置是解决"跨域"问题的
//
//你的项目是**前后端分离**：
//
//- 前端（Vite 开发服务器）跑在 `http://localhost:5173`
//- 后端（Spring Boot）跑在 `http://localhost:8080`
//
//浏览器有个**安全策略叫"同源策略"**：页面只能访问"和它自己同源"的地址。怎么算同源？**协议 + 域名 + 端口**三个都一样才算同源。
//
//```
//前端页面：   http://localhost:5173
//后端接口：   http://localhost:8080
//              ↑ 端口不一样 → 不同源！
//```
//
//所以在 5173 的页面上用 axios 调 8080 的接口，浏览器会**直接拦截这个请求**——这就是"跨域问题"。
// 不是后端拒绝，是**浏览器**在中间拦着不让你发。没有这段配置，你前端一调后端接口，控制台全报 CORS 错误。
//
//## 解决方案：后端告诉浏览器"哪些人是我允许的"
//
//`addCorsMappings` 干的事就是：**在响应头上盖一个章，声明"这些地址可以访问我"**。
//
//```java
//registry.addMapping("/**")                  // 对后端所有接口生效
//        .allowedOriginPatterns(             // 允许这些"来源"（前端地址）访问
//                "http://localhost:5173",
//                "http://localhost:5174",
//                "http://localhost:5175",
//                "http://127.0.0.1:5173",    // 127.0.0.1 和 localhost 是同一个东西
//                "http://127.0.0.1:5174",
//                "http://127.0.0.1:5175"
//        )
//        .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")  // 允许的请求方式
//        .allowedHeaders("*")                // 允许带任何请求头（比如 Authorization）
//        .allowCredentials(true);            // 允许携带凭证（cookie、token 等）
//```
//
//逐行翻译：
//
//| 代码 | 人话 |
//|---|---|
//| `addMapping("/**")` | 给**所有接口**开这个口子（`/**` = 全部路径） |
//| `allowedOriginPatterns(...)` | 白名单：**只有这几个地址**的页面能调我的接口。其他地址来了照样被浏览器拦 |
//| `allowedMethods(...)` | 允许的请求方式：GET/POST/PUT/DELETE/OPTIONS |
//| `allowedHeaders("*")` | 请求头随便带——你之前学的 `Authorization: Bearer xxx` 就属于请求头，不放开它 token 就传不过来了 |
//| `allowCredentials(true)` | 允许携带登录凭证（token/cookie） |
//
//前端地址写了好几个（5173/5174/5175、127.0.0.1），是因为 Vite 开发服务器换个端口就要改——都是本机调试时可能用到的。
//
//## 现在把之前学的串起来：OPTIONS 为什么放行
//
//之前讲 `JwtInterceptor` 白名单时有这一行：
//
//```java
//if (uri.startsWith("/api/auth") || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
//    return true;
//}
//```
//
//**OPTIONS 请求就是浏览器跨域时发的"试探请求"（预检 preflight）**：在真正发请求之前，
// 浏览器先发一个 OPTIONS 问后端"你允许我调吗？"，后端用 CORS 配置的响应头回答"允许"。
// 如果连这个试探都被拦截器 401 了，真正的请求根本没机会发。所以拦截器必须放行 OPTIONS——这就是两段配置配合起来的原因：
//
//1. `addCorsMappings` 告诉浏览器"这个后端允许跨域"；
//2. `JwtInterceptor` 的 OPTIONS 白名单确保"试探请求"不被当成未登录拦下来。
//
//## 总结
//
//`addCorsMappings` = **给后端开跨域的白名单**。前后端端口不同 → 浏览器默认拦截 → 这段配置在响应头盖"允许章" → 5173 的前端才能正常调到 8080 的后端。它跟你学的 token、拦截器没冲突，反而是配合关系：**CORS 解决"能不能连"，拦截器解决"连上了是谁"**。