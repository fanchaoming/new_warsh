# DTO 设计 & 多表查询讲解

> 本文档讲解 2026-08-06 问答整理的三个问题：**① 订单详情的"关联"到底写在哪；② DTO 的字段是根据什么定义的；③ 实际开发者写多表查询的几种做法**。
>
> - 快速复习入口见 [`知识点总结-历史问答精华.md`](./知识点总结-历史问答精华.md)
> - 速查：文末有【易错点速查表】

---

## 一、你找不到的"关联"：这个项目的联查是怎么写的

### ❓ 你问过：我并没有看到哪里有什么关联（没找到 @Select 也没有 JOIN）

**知识点 1：`LaundryOrderMapper` 是空的——本项目没有 `@Select` 也没有 XML**

```java
@Mapper
public interface LaundryOrderMapper extends BaseMapper<LaundryOrder> {
}
```

项目用的是 **MyBatis-Plus**，单表增删改查全由 `BaseMapper` 提供，所以 Mapper 接口里一行自定义 SQL 都没有。之前提到的两种联查做法，本项目选的是**第二种：手动拼装**。

**知识点 2："关联" = 按外键查其他表 + `set` 拼装（位置：`OrderController.detail()`）**

```java
// OrderController.java:94-109
LaundryService service = laundryServiceService.getById(order.getServiceId()); // 查服务表
User user = userService.getById(order.getUserId());                          // 查用户表

OrderDetailResponse detail = new OrderDetailResponse();
detail.setId(order.getId());
detail.setUsername(user != null ? user.getUsername() : "-");      // ← 来自 user 表
detail.setPhone(user != null ? user.getPhone() : "-");            // ← 来自 user 表
detail.setServiceName(service != null ? service.getName() : "-"); // ← 来自 service 表
detail.setServiceDescription(service != null ? service.getDescription() : "-"); // ← 来自 service 表
...
```

**"关联"的本质**：`order` 表里只有外键 `user_id` 和 `service_id`（`LaundryOrder.java:15-18`），没有用户名、手机号、服务名。代码做的事就是：拿 `order.getUserId()` 去用户表查一行，拿 `order.getServiceId()` 去服务表查一行，把查到的字段塞进 DTO。**每一条 `set` 就是一个 JOIN 的等价物**。

**知识点 3：`OrderDetailResponse` 每个字段的来源**

| OrderDetailResponse 字段 | 来源 |
| --- | --- |
| id, userId, serviceId, status, totalPrice, createTime, updateTime | `order` 表（LaundryOrder 实体） |
| username, phone | `user` 表（User 实体） |
| serviceName, serviceDescription | `service` 表（LaundryService 实体） |

**知识点 4：如果写成 `@Select` JOIN，长什么样**

```java
@Select("SELECT o.id, o.user_id, o.service_id, o.status, o.total_price, o.create_time, o.update_time, " +
        "u.username, u.phone, s.name AS service_name, s.description AS service_description " +
        "FROM `order` o " +
        "LEFT JOIN user u ON o.user_id = u.id " +
        "LEFT JOIN service s ON o.service_id = s.id " +
        "WHERE o.id = #{id}")
OrderDetailResponse selectDetailById(Long id);
```

两个细节：

- **表名要加反引号**：`order` 是 MySQL 保留字，实体类里 `@TableName("`order`")` 已经印证了这一点。
- **字段自动映射**：DTO 的 `serviceName` 对应列的 `service_name`，靠 MyBatis 的 `map-underscore-to-camel-case` 配置（Spring Boot 集成默认开启）自动转换，不用手写 resultMap。

两种方式结果一样：**SQL JOIN 是数据库帮你做"按外键找关联行"，手动拼装是 Java 代码自己做**。单条详情、表又小，手动拼更简单直观，所以这个项目这么写了。

**知识点 5：实体类是"单表快照"，多出来的字段只能放 DTO**

`LaundryOrder.java:26-36` 里有一段被注释掉的字段（username、serviceName 等）——那是不行的写法。实体是"一张表的映射"，如果硬塞表里没有的字段，必须加 `@TableField(exist = false)` 告诉 MyBatis-Plus"这列表里没有"，否则自动 SQL 会把它当表列去查，直接报错。多表字段的正确归宿就是 DTO。

---

## 二、DTO 字段怎么定：三类类的"镜子"

### ❓ 你问过：dto 层里的 response 或者 request 类是根据什么来定义的？怎么知道要有哪些字段，根据业务逻辑来吗？

**知识点 6：三类类各有各的"镜子"**

| 类 | 镜子 | 一个字段对应什么 |
| --- | --- | --- |
| Entity（实体） | **数据库表** | 表的一个列 |
| Request | **前端要传什么** | 表单的一个输入项 |
| Response | **前端要显示什么** | 页面展示的一项数据 |

所以"根据业务逻辑来"是对的，但更精确的说法是：**Entity 由表结构决定（先建表），Request/Response 由接口契约决定（先想页面/需求）**。

**知识点 7：三步推导法**

1. **看前端页面（或接口文档）**：登录页有几个输入框 → `LoginRequest` 就有几个字段；
2. **问"这个接口要返回什么给页面用"**：页面每用到一条数据 → Response 就加一个字段；
3. **问"这个接口要前端提交什么"**：每提交一项 → Request 就加一个字段。

**知识点 8：项目里的四个例子对照**

- `LoginRequest.java:6-9`：登录页就俩输入框 → 就 `username`、`password` 两个字段，外加 `@NotBlank` 校验（每个校验注解对应一个字段）。
- `CreateOrderRequest.java:7`：下单页面只需要用户选一个服务 → 就一个 `serviceId`。userId 不用传，从 token 里拿（`OrderController.java:42` 的 `loginUser.getUserId()`）。
- `LoginResponse.java:4-7`：登录后前端要存 token、要显示用户名和角色 → `token`、`userId`、`username`、`role`。
- `OrderDetailResponse.java`：订单详情页要展示"谁下的单（用户名、手机号）+ 什么服务（名称、描述）+ 订单本身" → = order 表字段 + user 表 2 个字段 + service 表 2 个字段。

**知识点 9：Response 与 Entity 的两种方向（不矛盾）**

| 方向 | 原因 | 例子 |
| --- | --- | --- |
| Response 比 Entity **少**字段 | 隐藏敏感/内部字段（过滤方向） | 用户信息里不返回 password |
| Response 比 Entity **多**字段 | 联表聚合，字段来自多张表（聚合方向） | 订单详情里带用户名、服务名 |

---

## 三、实际开发者怎么写多表查询（四种方案）

### ❓ 你问过：实际开发者需要自己写 `@Select` JOIN 吗？还是像项目代码那样，还是用其他写法？

先给结论：**不是必须的，手写 `@Select` 只是多种做法之一**。简单联查有人这么写，但更常见的其实是"别手写 SQL"的方案。

**知识点 10：现在写法的隐患——N+1 问题**

一条条查的写法（`查订单 → 查用户 → 查服务`）对**单条详情**没问题；但如果是**列表**（N 条订单），就要执行 N×2+1 条 SQL，数量上来就慢了。这就是 N+1 问题，写列表接口时必须规避。

**知识点 11：方案 A —— 批量查询 + 内存组装（MyBatis-Plus 生态的主流做法）**

MP 本身不支持 wrapper 联查，所以"批量查 + 内存组装"就是 MP 项目里替代 JOIN 的日常写法。固定 3 条 SQL，不管多少订单：

```java
public List<OrderDetailResponse> listDetailByUserId(Long userId) {
    List<LaundryOrder> orders = orderService.listByUserId(userId);
    if (orders.isEmpty()) return Collections.emptyList();

    // 1. 收集外键（去重）
    Set<Long> userIds = orders.stream().map(LaundryOrder::getUserId).collect(Collectors.toSet());
    Set<Long> serviceIds = orders.stream().map(LaundryOrder::getServiceId).collect(Collectors.toSet());

    // 2. 两条批量查询，拿到所有用户和服务
    Map<Long, User> userMap = userService.listByIds(userIds).stream()
            .collect(Collectors.toMap(User::getId, u -> u));
    Map<Long, LaundryService> serviceMap = serviceService.listByIds(serviceIds).stream()
            .collect(Collectors.toMap(LaundryService::getId, s -> s));

    // 3. 内存组装，全部是 Map.get，不再是数据库查询
    return orders.stream().map(o -> {
        OrderDetailResponse d = new OrderDetailResponse();
        d.setId(o.getId());
        d.setUsername(userMap.get(o.getUserId()) != null ? userMap.get(o.getUserId()).getUsername() : "-");
        d.setServiceName(serviceMap.get(o.getServiceId()) != null ? serviceMap.get(o.getServiceId()).getName() : "-");
        // ...其余字段
        return d;
    }).collect(Collectors.toList());
}
```

**知识点 12：方案 B —— SQL 写 XML，不写 `@Select` 字符串**

JOIN 复杂（多表、子查询、动态条件）时，团队一般写 XML mapper。原因：`@Select` 里拼多行 SQL 引号转义痛苦、没有语法高亮、无法复用 SQL 片段（`<sql>`）、没有动态标签（`<if>`、`<foreach>`）：

```xml
<!-- Mapper 接口里只声明：OrderDetailResponse selectDetailById(Long id); -->
<select id="selectDetailById" resultType="com.laundry.dto.OrderDetailResponse">
    SELECT o.id, o.user_id, u.username, u.phone,
           o.service_id, s.name AS service_name, s.description AS service_description,
           o.status, o.total_price, o.create_time, o.update_time
    FROM `order` o
    LEFT JOIN user u ON o.user_id = u.id
    LEFT JOIN service s ON o.service_id = s.id
    WHERE o.id = #{id}
</select>
```

**知识点 13：方案 C —— 数据库视图（最省心的"不写 SQL"）**

把联查做成一张视图，MyBatis-Plus 就能像操作单表一样操作它，查询、分页、`LambdaQueryWrapper` 全照常用：

```sql
CREATE VIEW v_order_detail AS
SELECT o.id, o.user_id, u.username, u.phone,
       o.service_id, s.name AS service_name, s.description AS service_description,
       o.status, o.total_price, o.create_time, o.update_time
FROM `order` o
LEFT JOIN user u ON o.user_id = u.id
LEFT JOIN service s ON o.service_id = s.id;
```

然后建 `@TableName("v_order_detail")` 的实体（或直接映射到 DTO），一次 SQL 搞定。代价：视图在数据库里维护，只读不写。很多项目对"读模型"就是这么干的。

**知识点 14：方案 D —— 冗余字段（快照）**

真实订单业务里，订单表往往直接存 `service_name`、`total_price` 的**下单时快照**，不联查。因为服务价格/名称以后会改，订单应该记录"当时"的信息而不是"现在"的信息。代价是数据冗余、要维护一致性，但查询变成纯单表。

**知识点 15：什么时候真得手写 JOIN**

- 复杂统计报表（多表分组聚合）；
- 跨多张表的动态筛选 + 分页排序；
- 数据量大、内存组装浪费内存的场景。

**知识点 16：总结表**

| 场景 | 现实里怎么选 |
| --- | --- |
| 简单联查、量小 | 方案 A（内存组装）或手写一条 @Select，都常见 |
| JOIN 复杂/动态条件 | 方案 B（XML） |
| 不想写 SQL、读多写少 | 方案 C（视图） |
| 订单类业务 | 方案 D（快照冗余） |

你项目现在单条详情手动拼完全没问题（不存在 N+1，只有一条）；真要注意的是以后写"订单列表带用户名"这类接口时，**别在循环里查数据库，用方案 A**。

> 其他生态一句话：换 MyBatis-Flex（MP 的替代品，原生支持联查）、或用 Spring Data JPA（QueryDSL/JOOQ 类型安全查询）——另一套生态，毕设阶段不用考虑。

---

## 四、易错点速查表

| # | 易错点 | 一句话记法 |
| --- | --- | --- |
| 1 | 本项目没有 @Select/XML | Mapper 继承 BaseMapper，联查是 Controller 里手动 set 拼装的 |
| 2 | "关联"是什么 | 按外键（user_id/service_id）查其他表 + set 进 DTO，一条 set 顶一个 JOIN |
| 3 | `order` 是 MySQL 保留字 | 表名必须加反引号 `order` |
| 4 | `service_name` → `serviceName` | map-underscore-to-camel-case 自动转换（Spring Boot 默认开） |
| 5 | 实体只能映射一张表 | 多表字段塞实体要 `@TableField(exist = false)`，否则自动 SQL 报错 |
| 6 | DTO 字段怎么定 | Entity 照表、Request 照"前端传什么"、Response 照"前端显示什么" |
| 7 | Response 与 Entity 的关系 | 可以少字段（隐藏 password），也可以多字段（联表聚合） |
| 8 | N+1 问题 | 循环里查数据库是大忌；批量 `listByIds` + 内存 Map 组装 |
| 9 | 复杂 SQL 写哪 | 写 XML 不写 @Select 字符串（动态标签、复用、高亮） |
| 10 | 视图 | 联查做成 VIEW，MP 单表操作照用，读多写少的省心方案 |

---

## 附：相关源码位置

| 文件 | 相关知识点 |
| --- | --- |
| `controller/OrderController.java` | 知识点 2（手动拼装：`detail()` 94-109 行）、知识点 8（token 里拿 userId） |
| `mapper/LaundryOrderMapper.java` | 知识点 1（空的 Mapper，继承 BaseMapper） |
| `entity/LaundryOrder.java` | 知识点 3/5（外键字段、被注释的错误写法） |
| `dto/OrderDetailResponse.java` | 知识点 3/8/9（多表聚合的 Response） |
| `dto/LoginRequest.java` | 知识点 8（Request = 前端传什么） |
| `dto/CreateOrderRequest.java` | 知识点 8（下单只传 serviceId） |
| `dto/LoginResponse.java` | 知识点 8/9（Response 过滤 password） |
