# Redis 缓存学习笔记 —— 第一阶段：基础 + Cache Aside 实战

> 项目：社区洗衣订单系统（Spring Boot 2.7.18 + MyBatis-Plus + MySQL）
> 学习目标：从零掌握 Redis 缓存，全部实战绑定本项目的真实接口
> 本文档记录第一阶段（基础概念 + 服务列表缓存实战），后续阶段续写

---

## 一、为什么需要 Redis 缓存？

**Redis 是什么**：一个**内存**键值对数据库。数据存在 RAM 里而不是磁盘上，读写是**微秒级**；MySQL 是毫秒级，差约 1000 倍。

**本项目中的典型痛点**（`StatController.java` 的统计接口）：

```java
// 每次请求都要 COUNT 全表 —— 订单到 10 万条时，这个查询可能耗时 200ms+
data.put("todayOrders", laundryOrderService.countTodayOrders());
data.put("monthOrders", laundryOrderService.countCurrentMonthOrders());
```

**缓存思路**：把 COUNT 结果存到 Redis，设 5 分钟过期。过期时间内的所有请求直接读 Redis（约 1ms），不碰数据库。

**什么数据适合缓存**（三个特征）：
1. **读多写少** —— 服务列表、公告列表，用户天天看，管理员偶尔改
2. **数据变化慢** —— 不是实时性要求高的数据
3. **可以容忍短暂过期** —— 缓存旧 1 分钟也没人发现

---

## 二、核心模式：Cache Aside（旁路缓存）

```
用户请求 → 查 Redis
              ├─ 命中 → 直接返回（不碰数据库，~1ms）
              └─ 未命中 → 查 MySQL（~100ms）→ 写入 Redis → 返回
```

**写数据时**：先更新数据库，**再删缓存**（不是更新缓存！原因见第五节）。

**完整闭环**（本项目服务列表的例子）：

```
T1: 管理员 PUT /api/services/1（改服务名）
    → @CacheEvict 触发：把 services::all 从 Redis 里【删掉】

T2: 用户 GET /api/services
    → 查缓存：services::all 不存在 → 未命中
    → 查数据库 → 拿到新数据 → 写回缓存 → 返回
```

**只做缓存不做失效 = 带 bug 的缓存**。`@Cacheable`（读缓存）和 `@CacheEvict`（删缓存）永远配套出现。

---

## 三、环境搭建（Windows）

三种方案任选其一，验证方式都是 `redis-cli ping`，返回 `PONG` 即成功：

| 方案 | 命令 | 适合 |
|---|---|---|
| winget | `winget install --id Redis.Redis -e`（管理员 PowerShell） | 最简单 |
| Docker | 启动 Docker Desktop 后 `docker run -d --name redis -p 6379:6379 redis:7-alpine` | 已有 Docker |
| WSL | `wsl` → `sudo apt install redis-server -y` → `sudo service redis-server start` | 已有 WSL |

**服务装完第一步永远是验证它活着**：`redis-cli ping`

---

## 四、项目实战改造（服务列表缓存）

### 4.1 改动清单

| 文件 | 做了什么 |
|---|---|
| `pom.xml` | 加 `spring-boot-starter-data-redis` 依赖（2.7 自带版本管理，不用写版本号） |
| `application.yml` | 加 Redis 连接（host: localhost, port: 6379） |
| `RedisConfig.java`（新建） | 序列化配置 + 缓存管理器 |
| `LaundryServiceService` | 接口声明 `listAll()` |
| `LaundryServiceServiceImpl` | 实现 + `@Cacheable` |
| `ServiceController` | 查询走缓存，写操作加 `@CacheEvict` |

### 4.2 application.yml 配置

```yaml
spring:
  redis:
    host: localhost
    port: 6379
```

### 4.3 RedisConfig 的关键点

**为什么要配序列化**：Redis 里只能存"字节"，Java 对象进 Redis 必须序列化。Spring 默认的 JDK 序列化存进去是二进制乱码（`\xAC\xED\x00\x05...`），redis-cli 看不出内容、别的语言读不了。所以要改成：**key 用 String、value 用 JSON**。

**两个必踩的坑**（配置里已解决）：
1. `GenericJackson2JsonRedisSerializer` 默认的 ObjectMapper **不认识 `LocalDateTime`** → 必须手动 `registerModule(new JavaTimeModule())`，否则缓存含时间字段的实体（如 Notice）直接抛异常
2. 必须 `activateDefaultTyping(...)` 把类型信息（`@class` 字段）写进 JSON，否则反序列化时 `List<LaundryService>` 会变成 `List<LinkedHashMap>`

**两个 Bean 各管一摊**：
- `redisTemplate`：手动操作 Redis 用（第二阶段统计接口实战会用到）
- `cacheManager`：`@Cacheable` 注解背后的执行者，决定 TTL、key 格式、序列化方式

### 4.4 @Cacheable 的用法

```java
@Override
@Cacheable(cacheNames = "services", key = "'all'")
public List<LaundryService> listAll() {
    return list(new LambdaQueryWrapper<LaundryService>().orderByAsc(LaundryService::getId));
}
```

- `cacheNames = "services"`：缓存区名字 → Redis 里的 key 是 `services::all`
- `key = "'all'"`：固定 key（listAll 没有参数，所有人查同一份列表）。**引号不能省**——key 里写的是字符串字面量，不是变量
- 执行流程：先查缓存 → 命中直接返回、不执行方法体 → 未命中执行方法查库、返回值自动写缓存

**为什么查询要从 Controller 挪到 Service**：`@Cacheable` 靠 Spring AOP 代理生效，只能加在 Bean 方法上。更重要的原因是分层——"数据从哪来"是数据访问层的职责，Controller 只负责接请求。

### 4.5 @CacheEvict 的用法

```java
@PutMapping("/{id}")
@CacheEvict(cacheNames = "services", allEntries = true)
public ApiResponse<?> updateService(@PathVariable Long id, @RequestBody LaundryService service) { ... }
```

- `allEntries = true`：清空 `services` 缓存区的全部 key（服务列表只有一条缓存，全清最省事）
- create / update / delete 三个写操作都要加（**任何改变数据的地方都要让缓存失效**）

---

## 五、为什么"删缓存"而不是"更新缓存"？

因为**删除是安全的**：
- 删失败 → 最坏情况是下次查询未命中、查库重建，数据依然正确
- 更新失败 → 缓存里留下脏数据，而且没人知道，一直错到 TTL 过期

业界惯例（Cache Aside 标准写法）：**先更新数据库，再删缓存**。删比更新可靠。

---

## 六、验证方法（重要！）

### 6.1 SQL 日志是缓存的"测谎仪"

项目已配置 `mybatis-plus.configuration.log-impl: StdOutImpl`，每次执行 SQL 都会打印到控制台：

```bash
curl http://localhost:8080/api/services   # 第一次：控制台打出 SELECT（走了数据库）
curl http://localhost:8080/api/services   # 第二次：没有任何 SQL 日志（命中缓存！）
```

### 6.2 redis-cli 查看缓存内容

```bash
redis-cli keys *        # 看到 services::all
redis-cli GET services::all
```

**"乱码"识别**：Windows CMD 用 GBK 编码，Redis 里是 UTF-8，中文会被 redis-cli 转义成 `\xe6\x99\xae` 这种字节序列（= "普"）。这**不是**真乱码——只要输出有 JSON 结构（引号、大括号、`@class` 字段），说明序列化配置是对的。

- 真乱码（JDK 默认序列化）：`\xAC\xED\x00\x05t\x00\x04...` —— 无任何结构
- 让 CMD 显示中文：

```bash
chcp 65001             # 切换终端到 UTF-8 代码页
redis-cli --raw GET services::all
```

---

## 七、亲手实验（理解了才算学会）

### 实验 A：亲眼看到 @CacheEvict 删缓存

```bash
# ① 先查一次接口，确保缓存存在
curl http://localhost:8080/api/services
redis-cli keys *              # 看到 services::all

# ② 用管理员账号登录拿 token，PUT 修改一条服务
# ③ 马上看 Redis
redis-cli keys *              # services::all 消失了！这就是 @CacheEvict 干的
```

### 实验 B：反证（去掉 @CacheEvict 会怎样）

把 `ServiceController.updateService` 上的 `@CacheEvict` 注释掉 → 重启 → 改服务名 → 再查接口：

- 结果：用户查到的还是**旧名字**（缓存没被清，一直躺着旧数据，30 分钟 TTL 内不会自己更新）
- 做完**记得恢复注解**。这个坑一辈子不会再踩。

---

## 八、第一阶段知识点总结

1. **为什么用缓存**：读多写少的数据，内存比磁盘快 1000 倍
2. **Cache Aside 模式**：先查缓存 → 未命中查库 → 写回缓存；写数据 → 删缓存
3. **@Cacheable**：查询方法上加，自动实现"查缓存/查库/写回"
4. **@CacheEvict**：写方法上加，数据变了就删缓存（永远配套出现）
5. **序列化**：key 用 String、value 用 JSON，否则 Redis 里全是乱码
6. **TTL**：缓存 30 分钟自动过期，防止缓存永远不更新
7. **分层**：缓存是数据访问层（Service）的事，Controller 不关心数据从哪来
8. **删 > 更新**：缓存失效用删除，不用更新，删除失败最多重建，更新失败留下脏数据

---

## 九、待续（后续阶段）

- [ ] 第二阶段：手动控制缓存（RedisTemplate）—— 统计接口实战 + TTL 手动控制 + 缓存穿透/击穿/雪崩
- [ ] 第三阶段：JWT 黑名单（登出后 Token 失效）
