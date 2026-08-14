package com.laundry.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

@Component
public class JwtUtil {
//
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expire-ms}")
    private long expireMs;

    public String generateToken(Long userId, String username, String role) {
        Date now = new Date();
        Date expireDate = new Date(now.getTime() + expireMs);
//生成token
        return Jwts.builder()
                .claim("userId", userId)
                .claim("username", username)
                .claim("role", role)
                .setIssuedAt(now)
                .setExpiration(expireDate)
                .signWith(getSignKey(), SignatureAlgorithm.HS256)
                .compact();
    }
//验证token
    public Claims parseToken(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
//从yml文件里获取密钥
    private Key getSignKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
//`parseToken(String token)` 方法用于**解析和验证 JWT 令牌**。
// 它接收前端传来的 token 字符串，通过设置相同的签名密钥（`getSignKey()`）来校验 token 的签名是否合法
// 、是否被篡改，并提取出 token 中携带的载荷（Claims），例如 `userId`、`username`、`role` 以及签发时间、
// 过期时间等信息。如果验证失败（签名错误、过期、格式不正确等），会抛出异常。
// 通常用于在拦截器或控制器中获取当前登录用户的信息。
// 我想知道业务是什么样的，我想的是用户登录生成token，以后每次都会携带token，然后用户调用接口会对比一下token是否有问题
//这里只有前端传入token没有进行判断token是否发生改变呀
//
//
//
//`getSignKey()` 是一个**私有辅助方法**，负责根据配置文件中的 `jwt.secret` 字符串（UTF-8 编码）
// 生成一个符合 HMAC-SHA256 算法的 `Key` 对象。这个 Key 被用于签名（生成 token 时）
// 和验签（解析 token 时），确保了服务端签发的 token 只有拥有相同 secret 的服务端才能正确解析和信任。



//你的理解很准确，但有一个关键的**认知误区**：**`parseToken` 方法实际上已经完成了对 Token 是否被篡改的判断**，
// 只不过它不是通过“字符串对比”来实现的，而是通过**加密签名机制**自动完成的。
//
//针对你的疑问，我来拆解完整的业务逻辑和底层原理：
//
//### 1. 为什么说“判断了是否改变”？
//`parseToken` 内部调用了 `parseClaimsJws()`，注意这里的 **`Jws`** 代表 **Signed JWT（带签名的 JWT）**。
//
//- 当你生成 Token 时，`signWith` 方法会使用你的 `secret` 对 Header 和 Payload 进行哈希计算，
// 生成一个**数字签名**，附加在 Token 末尾。
//- 当你调用 `parseToken` 时，它会自动做三件事：
//  1. **验签（防篡改）**：用同样的 `secret` 重新计算 Payload 的签名，并与 Token 自带的签名对比。
//  **如果中间人修改了 Payload（比如把 userId 从 1 改成 2），签名匹配失败，`parseClaimsJws` 会直接
//  抛出 `SignatureException` 异常**。
//  2. **校验过期**：检查 `Expiration` 是否晚于当前时间，否则抛出 `ExpiredJwtException`。
//  3. **格式校验**：检查 JWT 格式是否标准。
//
//所以，**篡改判断的逻辑已经由 JJWT 库在底层实现了**，不需要你手动写 `if (token.equals(oldToken))`。
//
//---
//
//### 2. 完整的业务时序（你应该这样用）
//
//你的 `JwtUtil` 只负责“生成”和“解析/验证”。真正的业务拦截流程，通常由 **过滤器（Filter）**
// 或 **拦截器（Interceptor）** 完成：
//
//1. **登录**：用户登录成功 -> 调用 `generateToken` -> 返回 Token 给前端。
//2. **携带**：前端将 Token 放在请求头 `Authorization: Bearer <token>` 中。
//3. **拦截校验**（这是你代码中缺失的一环）：
//   - 后端编写一个 `JwtAuthenticationFilter`。
//   - 每次请求进入 Controller 前，拦截器提取请求头中的 Token。
//   - 调用 `jwtUtil.parseToken(token)`。
//   - **若抛出异常**（签名错误/过期）：直接拦截请求，返回 401 状态码（未授权），**不让其进入业务接口**。
//   - **若解析成功**：将解析出的 `Claims`（含 userId、role）存入 `ThreadLocal` 或
//   `SecurityContextHolder`，放行请求，让 Controller 直接使用当前用户信息。
//
//### 3. 你的代码目前缺少什么？
//目前你的 `JwtUtil` 很标准，但缺少**对业务层的异常处理封装**。建议补充一个方法，方便拦截器调用：
//
//```java
//public Claims parseTokenSafe(String token) {
//    try {
//        return parseToken(token);
//    } catch (ExpiredJwtException e) {
//        throw new RuntimeException("Token已过期，请重新登录");
//    } catch (SignatureException e) {
//        throw new RuntimeException("Token签名错误，可能被篡改");
//    } catch (Exception e) {
//        throw new RuntimeException("无效的Token");
//    }
//}
//```
//
//### 总结
//- **Token 是否改变**：`parseToken` 内部通过 `SignatureException` 来判断，不需要额外写逻辑。
//- **业务流转**：拦截器负责调用 `parseToken`，并根据是否抛异常决定“拒绝请求”还是“放行并填充用户信息”。
//- **你现在的代码**：工具类已经具备完整的安全校验能力，接下来你需要写一个 **Filter** 来真正使用它拦截接口。