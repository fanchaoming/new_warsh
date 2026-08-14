package com.laundry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

@TableName("service")
public class LaundryService {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private BigDecimal price;
    private String description;
//按理来说数据库类是被crud层调用的，但是这里好像没有crud层，
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
//这些问题正好是学 Spring Boot + MyBatis-Plus 的毕设最容易困惑的几个点，逐个拆开讲。
//
//## 1. 回复类为什么要 get/set？构造函数不行吗？
//
//核心原因：**JSON 序列化靠的是 getter，不是构造函数。**
//
//Jackson（Spring Boot 默认 JSON 库）把对象转成 JSON 时，
// 默认通过调用 `getXxx()` 方法取值；它不知道"该传哪几个参数调构造函数"。
// 反方向同理：JSON 转对象（Request 场景）默认要求**无参构造函数 + setter**——反射先建空对象，
// 再逐个调 setter 赋值。
//
//所以：
//- 回复类（Response）→ 需要 getter，负责序列化
//- 请求类（Request）→ 需要无参构造 + setter，负责反序列化
//
//构造函数不是完全不行，但要额外加 `@JsonCreator`/`@ConstructorProperties` 告诉 Jackson 参数映射关系，
// 非主流且麻烦。另外 MyBatis-Plus 实体映射、`BeanUtils.copyProperties()` 这些框架机制也都依赖 JavaBean 约定。
// 你项目里大概率用了 Lombok `@Data`，所以这些方法"看不见"——它们是被自动生成的，不是不存在。
//
//## 2. CreateOrderRequest 是实体类吗？
//
//不是。它是 **DTO（Data Transfer Object，数据传输对象）**，职责是接收前端 JSON。和实体类的区别：
//
//|     | Request/DTO | 实体 Entity |
//|---  |---          |---         |
//| 用途 | 接口入参/出参 | 映射数据库表 |
//| 标记 | 校验注解（@NotBlank 等） | `@TableName("表名")`、`@TableId` |
//| 字段 | 可以裁剪、改名、脱敏 | 与表列一一对应 |
//
//字段看着像，但职责完全不同。真正的实体类长这样：
//
//```java
//@TableName("orders")
//public class Order {
//    @TableId(type = IdType.AUTO)
//    private Long id;
//    private Long userId;
//    private Integer status;
//}
//```
//
//## 3. entity 层是什么？
//
//Entity 层就是**数据库对象的 Java 类**，与表一一对应。完整调用链：
//
//```
//Controller（收请求）
//   ↓ 传 DTO（Request）
//Service（业务逻辑）
//   ↓
//Mapper / DAO（MyBatis-Plus 自动生成 SQL）
//   ↓
//Entity ↔ 数据库表
//```
//
//分层归纳：
//- **Entity**：表结构映射，负责持久化
//- **DTO（Request/Response）**：接口进出数据，负责校验、裁剪、脱敏
//- **VO**：偏前端展示的视图对象（不少项目 DTO/VO 合并了）
//
//## 4. @NotBlank 注解
//
//来自 Jakarta Bean Validation（旧名 javax.validation），作用：**校验 String 不能为 null、不能是空串 `""`、不能全是空格**。`message` 是失败提示。
//
//完整用法三步：
//
//```java
/// / ① Request 字段上标注
//public class CreateOrderRequest {
//    @NotBlank(message = "username不能为空")
//    private String username;
//}
//
//// ② Controller 参数前加 @Valid 触发校验
//@PostMapping("/order")
//public ApiResponse<?> create(@RequestBody @Valid CreateOrderRequest req) {
//    ...
//}
//
//// ③ 校验失败抛 MethodArgumentNotValidException，
////    由 @RestControllerAdvice 全局异常处理器捕获，返回 message
//```
//
//同类注解：`@NotNull`（非 null）、`@NotEmpty`（非 null 且非空）、`@Size`、`@Min/@Max`、
// `@Email`、`@Pattern`。注意 `@NotBlank` 只用于 String，不加 `@Valid` 是不生效的。
//
//## 5. 这里没有数据库对象？为什么没看到"转对象"？
//
//有数据库对象，而且转换也存在——你的 `OrderDetailResponse`、`LoginResponse` 就是干这个的。只是两套框架设计不同，让你没认出来：
//
//|          | FastAPI         |           你这个项目         |
//|---       |---              |---                         |
//| ORM 对象 | SQLAlchemy Model | **Entity**（@TableName 类） |
//| 接口出入参 | Pydantic Schema | **DTO**（Request/Response） |
//| 转换写法 | `UserSchema.model_validate(db_obj)` | `BeanUtils.copyProperties(entity, dto)` |
//
//FastAPI 里"ORM 必须转 Pydantic 否则脏数据"，对应到 Spring 就是"**Controller 不该直接返回 Entity，
// 要转成 Response DTO**"。区别在于：FastAPI 不转会报错（强制），Spring 不转也能跑（所以不明显）。
// 你项目里 `OrderDetailResponse` 的存在，说明这层转换已经在做了。
//
//## 6. 为什么看不到增删改查？一个 save(order) 就完了？
//
//因为 **MyBatis-Plus 把 SQL 自动生成了**：
//
//- `noticeService` 继承自 `IService<Notice>`——这是 MyBatis-Plus 预置的通用 Service 接口，
// 已经带 `save`、`removeById`、`getById`、`list`、`updateById`、`page` 全套方法
//- 底层 Mapper 接口继承 `BaseMapper<Order>`，执行 `insert/selectById/deleteById/updateById`
//- 你调 `save(order)` 时，框架根据实体上的 `@TableName`/`@TableId` 反射拼出 INSERT SQL
//
//所以传统 `connection.execute("INSERT INTO ...")` 和手写 mapper XML 全被封装掉了。
// 复杂查询时用 LambdaQueryWrapper：
//
//```java
//List<Order> list = orderService.lambdaQuery()
//        .eq(Order::getUserId, userId)
//        .eq(Order::getStatus, 1)
//        .orderByDesc(Order::getCreateTime)
//        .list();
//```
//
//等价写法是 `new LambdaQueryWrapper<Order>().eq(...)`。只有特别复杂的 SQL
// 才需要在 Mapper 接口里自己写 `@Select` 注解或 XML。
//
//---
//
//一句话总结：回复类要 getter 是因为 Jackson 靠 getter 序列化；Request 是 DTO 不是实体，
// Entity 才是数据库对象；@NotBlank 是校验注解、靠 @Valid 触发；
// "脏数据问题"对应的是 Entity→Response DTO 转换（项目里已有 OrderDetailResponse 在做）；
// 增删改查则被 MyBatis-Plus 的 IService/BaseMapper 完全封装，
// 这就是你只看到 `save(order)`、`removeById(id)` 的原因。
