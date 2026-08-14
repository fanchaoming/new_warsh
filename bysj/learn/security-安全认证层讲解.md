# 洗衣机项目 Security 层详解（入门版）

> 面向人群：刚接触 Spring Boot / 前后端分离的同学
> 代码位置：`backend/src/main/java/com/laundry/security/`（共 4 个类）
>
> | 类 | 一句话职责 |
> | --- | --- |
> | `JwtUtil` | 签发 token、验证 token（工具类） |
> | `JwtInterceptor` | 门口保安：拦截请求、验 token、放行或拒绝 |
> | `LoginUser` | 当前登录用户的信息名片（userId/username/role） |
> | `UserContext` | ThreadLocal 暂存柜：请求期间存放当前用户 |

---

## 1. 这一层在解决什么问题

**HTTP 协议是"无状态"的**：服务器默认不记得你是谁，每一次请求都是独立的。

于是产生一个核心问题：

> 用户登录之后，再调用"查看我的订单"接口时，服务器怎么知道这个请求是张三发的，而不是随便什么人冒充的？

本项目的方案是 **JWT 令牌（JSON Web Token）**，整体思路可以打个比方：

| 现实世界 | 本项目 |
| --- | --- |
| 去前台办一张门禁卡 | 登录成功后后端签发 token |
| 进门刷卡 | 每次请求带上 `Authorization: Bearer <token>` |
| 保安验卡放行 | `JwtInterceptor` 验证 token |
| 卡里写着姓名、部门 | token 里写着 userId、username、role |

关键特点：**无状态（Stateless）**。服务器不保存"谁登录过"的记录，信息全部写在这张"卡"里。卡片有**数字签名**保护，别人改一个字符都会暴露。

---

## 2. 一个请求的完整旅程（先看全貌）

```
浏览器/前端                         后端
   │                                 │
   │  ① POST /api/auth/login         │
   │  {username, password}           │
   ├────────────────────────────────▶│ AuthController
   │                                 │  ├─ userService.login() 查数据库验证密码
   │                                 │  └─ jwtUtil.generateToken() 签发 token
   │  ② {token, userId, username...} │
   │◀────────────────────────────────┤
   │                                 │
   │  ③ GET /api/users/me            │
   │  Authorization: Bearer <token>  │
   ├────────────────────────────────▶│ JwtInterceptor.preHandle()
   │                                 │  ├─ 白名单(/api/auth、OPTIONS)? → 直接放行
   │                                 │  ├─ 没带 token? → 401
   │                                 │  ├─ token 无效/过期? → 401
   │                                 │  └─ 验证通过 → UserContext.set(LoginUser)
   │                                 │ UserController
   │                                 │  └─ UserContext.get() 拿到当前用户
   │  ④ 返回业务数据                 │
   │◀────────────────────────────────┤
   │                                 │ JwtInterceptor.afterCompletion()
   │                                 │  └─ UserContext.clear() 清理
```

三个阶段的通俗理解：

- **阶段一（登录发卡）**：登录成功才发 token，不发卡就不让你进业务区。
- **阶段二（带卡访问）**：前端把 token 存在本地（localStorage），之后每个请求都带上。
- **阶段三（无卡访问）**：不带 token 或 token 坏了 → 拦截器直接拦下，返回 401，请求根本到不了 Controller。

> 💡 为什么 Controller 里写的每个接口不用自己校验登录？
> 因为拦截器在请求**进入 Controller 之前**就已经把所有"无卡的人"拦在门外了。

---

## 3. 四个核心类逐个讲

### 3.1 `JwtUtil.java` —— 签发和验证 token 的工具类

```java
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;          // 签名密钥，从 application.yml 读

    @Value("${jwt.expire-ms}")
    private long expireMs;          // 过期时间（毫秒），本项目 86400000 = 24 小时

    // 生成 token
    public String generateToken(Long userId, String username, String role) {
        Date now = new Date();
        Date expireDate = new Date(now.getTime() + expireMs);
        return Jwts.builder()
                .claim("userId", userId)      // 往 token 里塞自定义信息
                .claim("username", username)
                .claim("role", role)
                .setIssuedAt(now)             // 签发时间
                .setExpiration(expireDate)    // 过期时间
                .signWith(getSignKey(), SignatureAlgorithm.HS256)  // 用 HS256 算法签名
                .compact();                   // 拼成字符串
    }

    // 解析 + 验证 token
    public Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignKey())  // 用同一个密钥验签
                .build()
                .parseClaimsJws(token)        // 注意是 Jws：带签名的 JWT
                .getBody();                   // 取出载荷（里面是 userId/username/role）
    }

    // 用配置里的 secret 字符串生成密钥对象
    private Key getSignKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
```

**逐点解释：**

- `@Component`：把 JwtUtil 交给 Spring 容器管理。这样别的类（如 JwtInterceptor）可以通过**构造器注入**直接使用它，不用自己 new。
- `@Value("${jwt.secret}")`：从 `application.yml` 的 `jwt.secret` 配置项取值。
- `generateToken`：**发卡**。把 userId、username、role 三个信息写进 token，签名，24 小时过期。
- `parseToken`：**验卡**。用同一个密钥重新计算签名、核对是否被篡改、检查是否过期，全部由 JJWT 库自动完成。
- `getSignKey`：HMAC-SHA256 是**对称加密**——签发和验证用的是同一个密钥，这个密钥就是配置文件里的 secret 字符串。

> ⚠️ 新手常见坑：HS256 要求 secret **至少 32 字节**，太短会抛 `WeakKeyException`。
> 本项目配置的 `laundry-demo-secret-2026-and-more-32bit` 刚好满足（39 个字节）。

**回答一个经典困惑："代码里没有对比 token 是否改变，怎么知道 token 被篡改了？"**

因为**签名机制本身就在做这件事**，不需要手写 `if (token.equals(旧token))`：

1. 发卡时：用 secret 对 token 内容算一个**数字签名**，附在 token 末尾。
2. 验卡时：用同一个 secret 重新算一遍签名，和 token 自带的签名对比。
3. 若中间人把 userId 从 1 改成 2（哪怕只改一个字符）→ 重新算出的签名对不上 → `parseClaimsJws` 直接抛 `SignatureException`。

`parseToken` 内部实际做了三件事：**验签（防篡改）+ 查过期 + 格式检查**，任何一步失败都会抛异常。这正是拦截器 `try-catch` 的用处所在。

---

### 3.2 `LoginUser.java` —— 当前登录用户的信息名片

```java
public class LoginUser {
    private Long userId;
    private String username;
    private String role;

    // 构造器 + 三个 getter ...

    // 把 JJWT 的 Claims（token 载荷）转换成自己的 LoginUser 对象
    public static LoginUser fromClaims(Claims claims) {
        Long userId = ((Number) claims.get("userId")).longValue();
        String username = (String) claims.get("username");
        String role = (String) claims.get("role");
        return new LoginUser(userId, username, role);
    }
}
```

**它是什么：** 一个**纯数据类（POJO）**，没有注解、没有 Spring 依赖，就是用来"装"当前登录用户的三个字段。就像一张名片，写着"我是谁、什么角色"。

**为什么要有它（解耦）：**

- `Claims` 是 JJWT 第三方库的类型。
- 如果业务代码（Controller/Service）到处直接用 `Claims`，那就和第三方库绑死了，以后换 JWT 库要改一堆代码。
- 用 `LoginUser` 自己的类型，业务代码只认识自己的类，第三方库只在 security 层内部使用。

> 💡 `fromClaims` 是**静态工厂方法**：一个"从 Claims 创建 LoginUser"的转换方法。
> 注意 `((Number) claims.get("userId")).longValue()` —— token 里存的 userId 读出来可能是 Integer/Long，统一转成 Long 更保险。

---

### 3.3 `UserContext.java` —— ThreadLocal 暂存柜

```java
public final class UserContext {
    private static final ThreadLocal<LoginUser> LOCAL = new ThreadLocal<>();

    private UserContext() {}   // 私有构造器：不允许 new，只能通过静态方法调用

    public static void set(LoginUser loginUser) { LOCAL.set(loginUser); }
    public static LoginUser get() { return LOCAL.get(); }
    public static void clear() { LOCAL.remove(); }
}
```

**ThreadLocal 是什么（重点）：**

- 它像一个**每人一格的文件柜**：每个线程存进去的数据，只有**自己那个线程**能取出来，线程之间互不干扰。
- 本项目里，Tomcat 处理每个请求时用**一个独立线程**跑完整个 Controller。所以：
  - 拦截器把当前用户 `set` 进 ThreadLocal；
  - 同一线程上的 Controller 用 `get` 就能取到**本请求**的用户；
  - 另一个用户的请求在另一个线程，`get` 到的是自己那份，**绝不会串号**。

**为什么用 ThreadLocal 而不是全局变量（static 字段）？**

- 全局变量所有请求共享 → 张三的请求可能读到李四的用户信息（并发安全问题）。
- ThreadLocal 天然按线程隔离 → 每个请求都安全地拿到"自己的"用户信息。
- 还省事：不用把 user 参数一层层往下传，任何地方 `UserContext.get()` 即可。

**为什么必须 `clear()`？**

Tomcat 使用**线程池**，请求结束后线程不会被销毁，而是被回收复用。如果不清理：

> 张三的请求结束后，ThreadLocal 里还残留着张三的信息；下一个复用了这个线程的李四的请求，`get()` 可能拿到**张三**的 userId —— 数据串号（俗称 ThreadLocal 内存泄漏）。

所以 `afterCompletion` 里必须 `UserContext.clear()`，用完即清。

---

### 3.4 `JwtInterceptor.java` —— 门口保安

```java
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) { ... }
    //                    ↑ 构造器注入：Spring 自动把现成的 JwtUtil 传进来

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        // ① 白名单：登录/注册接口 + 浏览器跨域预检(OPTIONS) 直接放行
        if (uri.startsWith("/api/auth") || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        // ② 检查请求头里有没有 "Authorization: Bearer xxx"
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(response, "未登录或token缺失");
            return false;   // 返回 false = 拦截，请求到此为止
        }

        try {
            // ③ 去掉 "Bearer " 前缀（substring(7)），拿到真正的 token 并验证
            String token = authHeader.substring(7);
            Claims claims = jwtUtil.parseToken(token);   // 验签+查过期，失败会抛异常
            UserContext.set(LoginUser.fromClaims(claims)); // 通过 → 把用户放进暂存柜
            return true;    // 返回 true = 放行，继续往下走到 Controller
        } catch (Exception e) {
            writeUnauthorized(response, "token无效或已过期");
            return false;
        }
    }

    @Override
    public void afterCompletion(...) {
        UserContext.clear();   // 请求处理完了，清理暂存柜
    }

    // 写一个 401 JSON 响应给前端
    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(401);
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.unauthorized(message)));
    }
}
```

**逐点解释：**

- **`HandlerInterceptor` 是 Spring MVC 的拦截器接口**。实现它，就可以在请求到达 Controller 之前（`preHandle`）和请求结束之后（`afterCompletion`）插入自己的逻辑。
- **`preHandle` 返回值就是开关**：`return true` 放行继续走；`return false` 拦住，请求不会到达 Controller。
- **白名单**：`/api/auth` 下的登录、注册接口本来就是"没登录的人"在用的，不能拦；`OPTIONS` 是浏览器的跨域预检请求，也不该拦。
- **构造器注入**：`JwtUtil` 和 `ObjectMapper` 都是 Spring 容器里的对象，Spring 会自动传进来，不需要自己 `new`。
- **`substring(7)`**：`"Bearer "` 正好 7 个字符，去掉前缀拿到真正的 token。
- **失败处理**：token 缺失、无效、过期，统一返回 **401 状态码 + JSON 错误信息**（`ApiResponse.unauthorized`），而不是让请求继续往下走。

> 💡 常见疑问："拦截器里只是把用户塞进 UserContext，为什么不在这检查角色权限？"
> 因为**登录校验**（你是不是合法用户）和**权限校验**（你有没有资格做这件事）是两件事。
> 本项目把角色校验放在了 Controller 里做（见第 5 节），这样更灵活——不同接口可以有不同的权限要求。

---

## 4. 配套类（不在 security 包，但密不可分）

### 4.1 `config/WebConfig.java` —— 给保安安排岗位

```java
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor).addPathPatterns("/api/**");
    }
}
```

- `@Configuration`：配置类，Spring 启动时自动执行里面注册的逻辑。
- `addPathPatterns("/api/**")`：**所有 `/api/` 开头的请求**都先经过 JwtInterceptor。
- 同一个文件里还配置了**跨域（CORS）**：允许 `localhost:5173~5175` 的前端访问后端。

### 4.2 `controller/AuthController.java` —— 发证的入口

```java
@PostMapping("/login")
public ApiResponse<LoginResponse> login(@Validated @RequestBody LoginRequest request) {
    User user = userService.login(request.getUsername(), request.getPassword());  // ① 验证账号密码
    String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole()); // ② 签发 token
    LoginResponse response = new LoginResponse(token, user.getId(), user.getUsername(), user.getRole());
    return ApiResponse.success(response);  // ③ 把 token 和用户信息返回给前端
}
```

**业务闭环**：登录成功 → 生成 token → 返回给前端 → 前端存起来 → 之后每次请求带着 → 拦截器验证 → 业务代码使用。**token 只在登录时签发一次**，注册接口不需要 token。

### 4.3 `common/ApiResponse.java` —— 统一响应格式

所有接口都返回 `{code, message, data}` 三件套，前端统一解析：

| 方法 | code | 含义 |
| --- | --- | --- |
| `success(data)` | 200 | 成功 |
| `fail(message)` | 500 | 业务失败 |
| `unauthorized(message)` | 401 | 未登录 / token 无效（拦截器返回的就是这个） |
| `forbidden(message)` | 403 | 已登录但没权限 |

### 4.4 `application.yml` —— 安全配置项

```yaml
jwt:
  secret: laundry-demo-secret-2026-and-more-32bit   # 签名密钥（≥32字节，别泄露）
  expire-ms: 86400000                                # 过期时间：24 小时
```

> ⚠️ 生产环境密钥绝不能写死在代码/配置里，应从环境变量读取；本项目是毕设演示所以直接写在了 yml 里。

---

## 5. 角色权限是怎么用的（role）

token 里存了 `role` 字段（`USER` / `ADMIN`），业务代码里这样用：

```java
// UserController.java 的例子：只有管理员能查看用户列表
@GetMapping
public ApiResponse<?> listUsers() {
    LoginUser loginUser = UserContext.get();
    if (loginUser == null || !UserRole.ADMIN.equals(loginUser.getRole())) {
        return ApiResponse.forbidden("仅管理员可查看用户列表");  // 403
    }
    ...
}
```

**权限流程**：拦截器（身份认证，确认是你）→ Controller 里再查 role（权限授权，确认你有资格）。

**为什么 role 写在 token 里不怕被篡改？** 因为 token 有签名保护——你把 `USER` 改成 `ADMIN` 之后签名就对不上了，`parseToken` 直接抛异常被拦下。

---

## 6. 常见问题 FAQ

**Q1：token 被篡改了怎么检测？**
不用手写对比逻辑。JJWT 库解析时会用 secret 重新计算签名并与 token 自带签名比对，不一致抛 `SignatureException`。拦截器 catch 到任何异常 → 401。

**Q2：token 过期了怎么办？**
`parseToken` 会抛 `ExpiredJwtException` → 拦截器返回 401。前端收到 401 后应提示"登录已过期"，清掉本地 token，跳回登录页重新登录。（本项目前端就是这么处理的）

**Q3：为什么要 `UserContext.clear()`？**
Tomcat 线程池复用线程，不清掉的话下一个请求可能读到上一个请求的用户信息（串号）。用完必清。

**Q4：拦截器（Interceptor）和过滤器（Filter）有什么区别？**
过滤器是 Servlet 层面的，更底层，所有请求（包括静态资源）都会经过；拦截器是 Spring MVC 层面的，在 Controller 前后起作用。本项目用拦截器就够了。

**Q5：为什么登录/注册接口不拦截？**
它们本身就是"还没登录的人"在用的，属于白名单（`/api/auth` 开头直接放行）。

**Q6：登录了但 token 丢了/换了浏览器怎么办？**
重新登录即可。因为服务器不保存会话（无状态），token 就是唯一凭证，丢了就只能再办一张卡。

**Q7：为什么用 JWT 而不是 Session？**
Session 需要服务器保存会话状态，适合同域名前后端不分离的传统项目；JWT 无状态、天然适合前后端分离 / 多端（Web、App）共用。

---

## 7. 自查清单（学完自测）

- [ ] 能说出 4 个类各自的职责（各一句话）
- [ ] 能画出"登录 → 请求 → 拦截 → 业务 → 清理"的完整流程
- [ ] 知道 `preHandle` 返回 `true/false` 分别代表什么
- [ ] 知道 `substring(7)` 为什么是 7
- [ ] 知道为什么不需要手写"token 是否被篡改"的判断
- [ ] 知道 ThreadLocal 是什么、为什么用完要 `clear()`
- [ ] 知道 401 和 403 的区别（未登录 vs 没权限）
- [ ] 知道白名单里为什么要放行 `/api/auth` 和 `OPTIONS`
