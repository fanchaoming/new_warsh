# MyBatis 分页拦截器与 XML 讲解

> 本文档讲解 2026-08-06 问答整理的内容：**① 为什么加个分页还要配拦截器；② XML 到底是什么、逐行怎么看**。
> 这两块是《实战-管理端订单分页与搜索.md》的地基，看不懂实战文档时先读这篇。
>
> - 快速复习入口见 [`知识点总结-历史问答精华.md`](./知识点总结-历史问答精华.md)
> - 相关主题：XML 属于多表查询的"方案 B"，见 [`DTO设计-多表查询-讲解.md`](./DTO设计-多表查询-讲解.md)
> - 速查：文末有【易错点速查表】

---

## 一、两个"拦截器"不是一个东西（名字撞车）

### ❓ 你问过：为什么加一个分页还要和拦截器扯上关系？

因为你项目里有两个都叫"拦截器"的东西，但它们根本不在一个世界：

| | JwtInterceptor（你学过的） | MybatisPlusInterceptor（分页这个） |
| --- | --- | --- |
| 在哪一层 | **Spring MVC**，站在 Web 应用前门 | **MyBatis**，站在数据库后门 |
| 拦截什么 | 进来的 **HTTP 请求**（带没带 token） | 执行的 **SQL 语句**（要不要加 LIMIT） |
| 什么时候跑 | 每个请求进 Controller 之前 | 每次 SQL 发给 MySQL 之前 |

**知识点 1：分页拦截器不是拦请求，是拦 SQL。** 名字一样，完全是两个东西。觉得"分页和拦截器扯上关系很奇怪"——因为你脑子里代入的是 JwtInterceptor 那种拦 HTTP 请求的拦截器。

---

## 二、为什么分页必须靠拦截器

### ❓ 你问过：为什么要这个拦截器？

**知识点 2：关键认知——你调 `selectOrderPage(page, ...)` 时，MyBatis 生成的 SQL 里根本没有 LIMIT**

```
你心里想的：SELECT ... WHERE ... LIMIT 10, 10     ← 第 2 页，每页 10 条
MyBatis 实际生成的：SELECT ... WHERE ...          ← 没带任何分页尾巴
```

`Page` 对象（page=2, size=10）只是**搭便车**跟着方法参数传过去了，但 MyBatis 默认没人读它——会把**全表所有订单**都查出来塞进 `page.records`，`page.total` 就等于查出来的条数。这就是"分页形同虚设"。

**知识点 3：分页拦截器就是那个"读 Page 对象的人"，它做两件事**

1. **先跑一条 `SELECT COUNT(*)`** 把总数填进 `Page.total`；
2. **把原 SQL 改写**，加一行 `LIMIT offset,size`。

打个比方：你带着"第 2 批、每批 10 份"的牌子去食堂（Page 对象），但食堂默认一份一份把所有人都打一遍。分页拦截器就是打饭窗口前的管理员，看到你的牌子，跟师傅说："先数数今天一共多少人（COUNT），然后只打第 11 到 20 份（LIMIT）。"没有这个管理员，师傅就直接全打了。

**知识点 4：所以那 10 行配置不是多此一举，它是 MyBatis-Plus 分页的发动机**——你写的 `new Page<>(page, size)` 是油门，拦截器才是引擎。

**验证方法**：把 `MybatisPlusConfig` 删掉重启，调用分页接口——返回的 `total` 永远等于 `records` 的条数，翻页无效果。这就是"没配拦截器"的典型症状。

---

## 三、XML 到底是什么，逐行怎么看

### ❓ 你问过：我看不懂 xml，很生气

**知识点 5：先吃定心丸——XML 里 90% 是普通 SQL，只有几个标签是新语法**

XML 就是"**装着 SQL 模板的文件**"。而且不用背，抄就能用——你只需要看懂它在干嘛。

**知识点 6：理解 XML 的钥匙——Java 方法 ↔ XML 一一对应**

```java
// Java 接口里的方法
IPage<OrderDetailResponse> selectOrderPage(Page<...> page,
                                           @Param("status") String status,
                                           @Param("keyword") String keyword);
```
```xml
<!-- XML 里 id 同名的那段 -->
<select id="selectOrderPage" ...>
```

**你调用 Java 方法的那一刻，MyBatis 就去 XML 里找 `id="selectOrderPage"` 的那段，把你传的 `status`、`keyword` 填进 `#{status}`、`#{keyword}`，拼成最终 SQL 执行。**

**知识点 7：逐行拆解**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC ...>                      ← 固定开头，每个 XML 都一样，抄就行，不用懂
<mapper namespace="com.laundry.mapper.LaundryOrderMapper">   ← 这份模板属于哪个接口（必须=接口全限定名）
    <select id="selectOrderPage"                 ← 这是一个查询方法，id 必须=接口方法名
            resultType="com.laundry.dto.OrderDetailResponse"> ← 查询结果一行行映射到这个 DTO 类
        SELECT o.id, o.user_id, ...              ← ↓ 从这里往下，全是普通 SQL，和 MySQL 里写的一模一样
        FROM `order` o
        LEFT JOIN user u ON o.user_id = u.id
        LEFT JOIN service s ON o.service_id = s.id
        <where>                                   ← 新语法①：自动管理 WHERE 和 AND
            <if test="status != null and status != ''">   ← 新语法②：如果 Java 传的 status 不是空，才拼下面这段
                AND o.status = #{status}          ← #{status}：占位符，运行时替换成你传的值
            </if>
            <if test="keyword != null and keyword != ''">
                AND (u.username LIKE CONCAT('%', #{keyword}, '%') OR ...)
            </if>
        </where>
        ORDER BY o.create_time DESC
    </select>
</mapper>
```

**知识点 8：新语法就这俩，翻译成人话**

| 写法 | 人话 | 关键细节 |
| --- | --- | --- |
| `<if test="...">` | **如果** | `status` 传了才加"按状态过滤"，没传这段直接跳过。这就是一个方法能应对多种参数组合的原因 |
| `<where>` | **智能兜底** | ① 你写 `AND o.status = ...`，如果它是第一个条件，它帮你去掉 `AND`（SQL 里第一个条件不能以 AND 开头）；② 所有 `<if>` 都不成立时，整个 `<where>` 不输出（SQL 里干脆没有 WHERE，查全量） |
| `#{status}` | **占位符** | 运行时替换成你传的值，MyBatis 用**预编译**方式传参——这就是防 SQL 注入的写法。**绝对不要**写 `'${status}'`（字符串拼接，注入漏洞） |

**知识点 9：为什么不能像之前一样用 LambdaQueryWrapper 写？**

LambdaQueryWrapper **只能查一张表**，而关键词要搜的是**用户表里的 username、服务表里的 name**——别的表的字段，必须 JOIN 三张表。而"**联表 + 动态条件 + 分页**"在 MyBatis 生态里的标准答案就是 XML：这正是《DTO设计-多表查询-讲解.md》里讲的**方案 B**。你不是在学新东西，你是在用以前讲过的方案 B 落地。

---

## 四、易错点速查表

| # | 易错点 | 一句话记法 |
| --- | --- | --- |
| 1 | 两个拦截器混淆 | JwtInterceptor 拦 HTTP 请求（前门）；MybatisPlusInterceptor 拦 SQL 执行（后门） |
| 2 | 没配拦截器分页不生效 | MP 生成的 SQL 没有 LIMIT，Page 对象没人读，total 永远等于条数 |
| 3 | 拦截器做两件事 | ① COUNT 拿总数填 total ② 改写 SQL 加 LIMIT |
| 4 | XML 是什么 | 装着 SQL 模板的文件，90% 是普通 SQL |
| 5 | 接口 ↔ XML 对应关系 | namespace=接口全限定名，id=方法名，靠它俩找到模板 |
| 6 | `<if>` 是人话的"如果" | 条件成立才拼 SQL，一个方法应对多种参数组合 |
| 7 | `<where>` 是智能兜底 | 自动去第一个 AND；条件全空时不输出 WHERE |
| 8 | `#{}` vs `${}` | `#{}` 预编译防注入；`${}` 字符串拼接会注入，禁用 |
| 9 | 为什么必须 XML | LambdaQueryWrapper 不能联表；联表+动态+分页=方案 B |

---

## 附：相关源码位置

| 文件 | 相关知识点 |
| --- | --- |
| `config/MybatisPlusConfig.java` | 知识点 3/4（分页拦截器配置，实战时新建） |
| `mapper/LaundryOrderMapper.java` | 知识点 6/7（方法 ↔ XML 对应） |
| `resources/com/laundry/mapper/LaundryOrderMapper.xml` | 知识点 7/8/9（SQL 模板，实战时新建） |
| `security/JwtInterceptor.java` | 知识点 1（对比：拦 HTTP 请求的拦截器） |
