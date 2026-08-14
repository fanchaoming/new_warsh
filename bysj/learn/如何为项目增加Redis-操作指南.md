# 如何为项目增加 Redis 缓存 —— 操作指南

> 适用：Spring Boot 2.7 + MyBatis-Plus 项目（以洗衣店项目为例）
> 本文是"照着做"的实施文档：从零把 Redis 缓存接入项目
> 配套学习笔记见《Redis缓存学习笔记-第一阶段.md》（概念、原理、实验）

---

## 一、实施总览：一共改 6 个文件

| 步骤 | 文件 | 动作 |
|---|---|---|
| 0 | 环境 | 确认 Redis 已安装并启动 |
| 1 | `pom.xml` | 加依赖 |
| 2 | `application.yml` | 加连接配置 |
| 3 | `config/RedisConfig.java` | **新建**（本项目最大头） |
| 4 | `service/LaundryServiceService.java` + `impl/LaundryServiceServiceImpl.java` | 查询方法下沉 + `@Cacheable` |
| 5 | `controller/ServiceController.java` | 查询改走 Service + 写方法加 `@CacheEvict` |
| 6 | 验证 | curl 两次看 SQL 日志 + redis-cli 查 key |

核心思路一句话：**配置类管好"怎么存"（序列化 + 过期时间），业务方法只管"存什么"（注解）**。

---

## 二、步骤 0：确认环境

```bash
redis-cli ping
```

返回 `PONG` 才继续。装 Redis 的三种方式（winget / Docker / WSL）见《Redis缓存学习笔记-第一阶段.md》第三节。

---

## 三、步骤 1：pom.xml 加依赖

Spring Boot 2.7 自带版本管理，**不用写版本号**：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

这个依赖带来两样东西：
- **RedisTemplate**：手动操作 Redis 的类
- **缓存抽象**：`@Cacheable` / `@CacheEvict` 注解背后的机制

---

## 四、步骤 2：application.yml 加连接

```yaml
spring:
  redis:
    host: localhost
    port: 6379
```

Redis 默认无密码，这两项就够。`RedisConnectionFactory` 会自动读这里的配置（步骤 3 里方法参数自动注入的就是它）。

---

## 五、步骤 3：新建 RedisConfig（核心，重点理解）

### 5.1 这个类要解决什么问题？

**Redis 只认识字节，不认识 Java 对象**。对象进 Redis 前必须翻译成字节（序列化），读出来再翻译回对象（反序列化）。翻译官就是**序列化器**：

```
对象 → 序列化器 → 字节（存进 Redis）
字节 → 序列化器 → 对象（读出来）
```

Spring 默认的翻译官是 `JdkSerializationRedisSerializer`，把对象翻译成 Java 特有的二进制，存进 Redis 长这样：

```
\xAC\xED\x00\x05t\x00\x04name...
```

人眼不可读、别的语言（Python/PHP）也读不了。所以我们要统一规则：**Key 用纯字符串，Value 用 JSON**——这就是 RedisConfig 里所有代码的总目标。

### 5.2 三步走（这个类的内在逻辑）

#### 第一步：造一个"会 JSON 翻译的序列化器"

```java
@Bean
public GenericJackson2JsonRedisSerializer jsonSerializer() {
    ObjectMapper om = new ObjectMapper();
    om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
    // ① 认识 Java 8 时间类型（LocalDateTime 等），不注册会直接抛异常
    om.registerModule(new JavaTimeModule());
    // ② 时间存成可读字符串 "2026-08-12T14:30:00"，而不是毫秒数字
    om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    // ③ 存类型信息（@class 字段），否则反序列化回不到原类型（变 LinkedHashMap）
    om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
            ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
    return new GenericJackson2JsonRedisSerializer(om);
}
```

Spring Data Redis 内置了 `GenericJackson2JsonRedisSerializer`，底层用 Jackson 的 `ObjectMapper`。**但它的默认 ObjectMapper 有两个坑**：

1. 不认识 `LocalDateTime`，一序列化就炸 → 用 `JavaTimeModule` 修复
2. 不保留类型信息，反序列化回来变成 `LinkedHashMap` 而不是原类型 → 用 `activateDefaultTyping` 修复

所以这里做的事是：**自己造一个没有坑的 ObjectMapper，塞给内置序列化器**。

#### 第二步：用这个翻译官武装 RedisTemplate

```java
@Bean
public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
    RedisTemplate<String, Object> template = new RedisTemplate<>();
    template.setConnectionFactory(factory);   // 告诉它连哪个 Redis
    StringRedisSerializer keySerializer = new StringRedisSerializer();
    GenericJackson2JsonRedisSerializer valueSerializer = jsonSerializer();
    // 4 个位置都要配：普通 key/value + Hash 的 key/value
    template.setKeySerializer(keySerializer);
    template.setHashKeySerializer(keySerializer);
    template.setValueSerializer(valueSerializer);
    template.setHashValueSerializer(valueSerializer);
    template.afterPropertiesSet();   // 固定写法：初始化检查
    return template;
}
```

- 参数 `RedisConnectionFactory factory` 是**自动注入**的（连接信息来自 yml），不用自己 new
- 配完这步，手动操作 Redis 已可用：`redisTemplate.opsForValue().set("user:1", user)`，redis-cli 里 GET 出来是干净的 JSON

#### 第三步：让 @Cacheable 也按同样的规矩办事

```java
@Bean
public CacheManager cacheManager(RedisConnectionFactory factory) {
    RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(30))   // 缓存 30 分钟过期
            .serializeKeysWith(RedisSerializationContext.SerializationPair
                    .fromSerializer(new StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair
                    .fromSerializer(jsonSerializer()));
    return RedisCacheManager.builder(factory)
            .cacheDefaults(config)
            .build();
}
```

**关键理解**：`@Cacheable` 是由 `CacheManager` 驱动的，**它不会用你上面配好的 RedisTemplate**，有自己的一套序列化配置。所以同样的规则必须在 CacheManager 里再说一遍，否则 `@Cacheable` 用回 JDK 序列化，第一步白做。

不设 TTL 的后果：缓存永远不过期，Redis 内存撑满后写不进新数据。

### 5.3 总开关：@EnableCaching

```java
@Configuration
@EnableCaching   // ← 不开它，@Cacheable / @CacheEvict 写了也没用
public class RedisConfig {
```

告诉 Spring："我要用缓存注解了，帮我创建代理"。**代理**是注解生效的机制——Spring 给带注解的 Bean 包一层"门卫"，方法被调用时门卫先拦一道（查缓存）。

### 5.4 完整代码

```java
package com.laundry.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        StringRedisSerializer keySerializer = new StringRedisSerializer();
        GenericJackson2JsonRedisSerializer valueSerializer = jsonSerializer();
        template.setKeySerializer(keySerializer);
        template.setHashKeySerializer(keySerializer);
        template.setValueSerializer(valueSerializer);
        template.setHashValueSerializer(valueSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public GenericJackson2JsonRedisSerializer jsonSerializer() {
        ObjectMapper om = new ObjectMapper();
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(om);
    }

    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30))
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(jsonSerializer()));
        return RedisCacheManager.builder(factory)
                .cacheDefaults(config)
                .build();
    }
}
```

---

## 六、步骤 4：Service 层加缓存查询方法

### 6.1 接口声明

```java
public interface LaundryServiceService extends IService<LaundryService> {
    List<LaundryService> listAll();   // 查询全部服务（按 id 升序），带缓存
}
```

### 6.2 实现类：查询方法 + @Cacheable

```java
@Service
public class LaundryServiceServiceImpl extends ServiceImpl<LaundryServiceMapper, LaundryService> implements LaundryServiceService {

    @Override
    @Cacheable(cacheNames = "services", key = "'all'")
    public List<LaundryService> listAll() {
        return list(new LambdaQueryWrapper<LaundryService>().orderByAsc(LaundryService::getId));
    }
}
```

注解放哪、怎么写（重点）：

```
┌──────────────────────────────────────────────┐
│ 方法级注解：放在 public 读方法的正上方           │
│                                              │
│  @Override                                  │
│  @Cacheable(cacheNames = "services",         │
│             key = "'all'")                  │
│  public List<LaundryService> listAll() {...} │
└──────────────────────────────────────────────┘
```

| 属性 | 意思 | 本项目值 |
|---|---|---|
| `cacheNames` | 缓存区名字（一个业务一块） | `"services"` |
| `key` | 缓存 key，实际 = `cacheNames::key` | `"'all'"`（常量，引号必须） |

**注解执行流程**（代理拦一道）：

```
调用 listAll()
  → 代理先查 Redis：services::all 有值吗？
      ├─ 有 → 反序列化 → 直接返回（方法体不执行，SQL 不打）
      └─ 没有 → 执行方法体 → 查库 → 结果写进 Redis → 返回
```

**为什么查询要从 Controller 下沉到 Service**：
1. `@Cacheable` 只能加在 Spring Bean 的方法上（代理生效），Service 是 Bean
2. 分层：数据从哪来是数据访问层的职责，Controller 只收请求
3. 复用：一个 `listAll()` 被多个 Controller 调用，缓存只加一次，所有入口生效

---

## 七、步骤 5：Controller 改造

### 7.1 查询方法：改走 Service

```java
@GetMapping
public ApiResponse<List<LaundryService>> listServices() {
    List<LaundryService> list = laundryServiceService.listAll();   // 原来直接查库，现在走缓存
    return ApiResponse.success(list);
}
```

### 7.2 写方法：加 @CacheEvict（读写的配套规则）

```java
// 增：新增了服务，旧缓存全部失效
@PostMapping
@CacheEvict(cacheNames = "services", allEntries = true)
public ApiResponse<?> createService(@RequestBody LaundryService service) { ... }

// 改
@PutMapping("/{id}")
@CacheEvict(cacheNames = "services", allEntries = true)
public ApiResponse<?> updateService(@PathVariable Long id, @RequestBody LaundryService service) { ... }

// 删
@DeleteMapping("/{id}")
@CacheEvict(cacheNames = "services", allEntries = true)
public ApiResponse<Void> deleteService(@PathVariable Long id) { ... }
```

**规则只有一条**：读方法 `@Cacheable`，写方法 `@CacheEvict`，永远配套出现。

- `allEntries = true`：清空整个 `services` 缓存区的 key（服务列表只有一条缓存，全清最省事）
- 为什么是"删"不是"改"：删除失败最多下次查库重建；更新失败会留下脏数据，没人知道，一直错到 TTL 过期

---

## 八、步骤 6：验证（必须做）

### 8.1 SQL 日志是"测谎仪"

项目已配置 MyBatis SQL 日志（`log-impl: StdOutImpl`），每次查库都会打印 SQL：

```bash
curl http://localhost:8080/api/services   # 第一次：控制台打出 SELECT（走了数据库）
curl http://localhost:8080/api/services   # 第二次：没有任何 SQL 日志（命中缓存！）
```

### 8.2 redis-cli 看缓存

```bash
redis-cli keys *          # 看到 services::all
redis-cli GET services::all
```

看到 `@class`、字段名、JSON 结构 = 序列化配置成功。中文显示成 `\xe6\x99\xae` 是 Windows 终端编码问题，不是乱码（解法：`chcp 65001` + `redis-cli --raw`）。

---

## 九、给项目"其他接口"加缓存的通用四步

以后任何接口要加缓存，照这个套路：

1. **确认方法在 Service 里**（不在就下沉：接口声明 + Impl 实现）
2. **读方法上加 `@Cacheable`**（无参数 → `key = "'常量'"`；有参数 → `key = "#参数名"`）
3. **所有写方法上加 `@CacheEvict(cacheNames = "同名的", allEntries = true)`**
4. **验证**：curl 两次无 SQL + 改数据后缓存被清

注意：实体含 `LocalDateTime` 字段时必须走本项目配置好的 JSON 序列化（JavaTimeModule 已注册），否则序列化抛异常。

---

## 十、常见坑清单

| 坑 | 现象 | 原因 | 解决 |
|---|---|---|---|
| 中文变 `\xe6\x99\xae` | redis-cli 显示"乱码" | Windows 终端 GBK vs Redis UTF-8 | `chcp 65001` + `--raw` |
| 序列化异常 | 缓存含 LocalDateTime 的实体报错 | 默认 ObjectMapper 不认识时间类型 | 注册 `JavaTimeModule` |
| 读出来变 Map | `getXxx()` 报错 | 没存类型信息 | `activateDefaultTyping` |
| 注解不生效 | 缓存永远不写 | ① 没开 `@EnableCaching` ② 加在 private 方法 ③ 同类内部 `this.xxx()` 自调用 | 对应修 |
| key 报 SpEL 错误 | 启动/调用报错 | `key = "all"` 缺引号 | `key = "'all'"` |
| 缓存永不更新 | 改完数据还是旧的 | 写方法漏了 `@CacheEvict` | 读 `@Cacheable`、写 `@CacheEvict` 配套 |
