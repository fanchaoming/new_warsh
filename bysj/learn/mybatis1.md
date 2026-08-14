两个问题其实是**同一个原则在两个层次上的应用**：接口是"契约"（只声明有什么能力），类是"实现"（真正干活）。理解了这个原则，两个"为什么"都能答。

## 一、为什么 Service 层要"接口 + 实现类"？只用类继承不行吗？

先直接回答：**技术上完全可以只用一个类**（`@Service class LaundryOrderService`，不写接口），很多项目就这么干，也能跑。但业界标准是接口+实现，因为接口提供了四个纯类给不了的东西：

| 接口带来的好处 | 具体场景 |
| --- | --- |
| ① 面向接口编程（依赖倒置） | Controller 只依赖 `LaundryOrderService`（接口），不依赖 `LaundryOrderServiceImpl`。将来要换实现（比如本地版换云版、测试换假实现），Controller 一行不用改 |
| ② 测试好 mock | Mockito 天生最擅长 mock **接口**；mock 具体类需要 CGLIB 特殊处理。写了接口，单元测试里 `mock(LaundryOrderService.class)` 轻轻松松 |
| ③ Spring 代理/事务 | `@Transactional` 要生效，Spring 得给 Bean 造一个**代理**，方法调用被代理拦下来才能加事务。面向接口的 JDK 动态代理是经典形态（现在 Spring Boot 默认也能代理类，所以不是硬门槛，但接口代理更干净） |
| ④ 契约即文档 | 别人看 `LaundryOrderService` 接口，一眼就知道"这个服务对外承诺了哪些能力"，不用翻实现代码 |

**关键认知**：一个接口配一个实现类，在只有一套实现的时候确实看着冗余——但它是**给未来留的口子**（第二套实现、mock、代理），是行业惯例不是多此一举。面试被问"为什么接口+实现"，答"面向接口编程、方便替换和测试"就够了。

> 你项目里的实际形态：`Controller` 里 `private LaundryOrderService orderService;`——**按接口类型注入**，Spring 从容器里找到 `LaundryOrderServiceImpl` 这个 Bean 塞给你。接口本身从不被实例化，它只是"引用类型"。

## 二、为什么 Mapper 是接口继承接口，而不是类继承类？

这个问题比第一个更深，答案也更本质。先看你的代码：

```java
public interface LaundryOrderMapper extends BaseMapper<LaundryOrder> {
    IPage<OrderDetailResponse> selectOrderPage(...);   // 你自己声明的
}
```

**Mapper 接口里没有任何一行实现代码**——`selectOrderPage` 只有签名，`BaseMapper` 里那十几个方法也只有签名。这是 Mapper 和 Service 层的根本区别：

| | Service 层 | Mapper 层 |
| --- | --- | --- |
| 实现类 | `ServiceImpl` **真有实现代码**（方法体里 `return baseMapper.insert(...)`） | 没有实现类，**谁都没有写实现** |
| 实现从哪来 | Spring 注入现成的类 | **MyBatis 在运行时用代理生成** |

所以问题的钥匙是：**类继承继承的是"方法体"，接口继承继承的是"方法签名"——而 Mapper 恰恰只需要签名，不需要方法体。** 因为方法体由 MyBatis 替你写。

拆开说：

1. **MyBatis 的代理机制要求接口**：MyBatis 给每个 Mapper 接口创建一个 **JDK 动态代理对象**（`Proxy.newProxyInstance`），这个技术**只认接口，不认类**。你调 `orderMapper.selectById(...)`，代理拦下来，拿方法名去注册表查 SQL 执行。所以 Mapper 必须是接口，这是直接技术原因。

2. **根本原因：Mapper 是"需求清单"，不是"实现"**：你告诉 MyBatis"我要 `selectById`、`insert` 这些操作"，MyBatis 照着实体类（`T = LaundryOrder`）把 SQL 生成好、把代理造好。如果 Mapper 是个类，就得有人在类里写方法体——那就变成"我自己实现"，MyBatis 存在的意义就没了。

3. **为什么继承 `BaseMapper<LaundryOrder>`**：因为你不想把 `selectById`、`insert`、`updateById` 这十几个方法签名重新声明一遍。`extends BaseMapper` 就是"我声明了这些方法"，MyBatis 就会为它们逐个注册 SQL；泛型 `T` 再告诉 MyBatis"针对哪张表生成"（读 `@TableName` 拿表名、读 `@TableField` 拿列名）。省声明 + 提供生成依据，一举两得。

4. **顺带一个语法点**：接口继承接口用 `extends`（继承声明），类实现接口才用 `implements`（履行契约）。你的 `LaundryOrderMapper extends BaseMapper` 是前者——它继承的是"签名清单"。Java 的类只能继承一个类，但接口可以继承多个接口，这也是 Mapper 用接口的好处之一。

## 三、一张对照表收尾

| | Service 层 | Mapper 层 |
| --- | --- | --- |
| 形态 | 接口（契约）+ 实现类（真代码） | 纯接口，零实现代码 |
| 继承什么 | 实现类继承 `ServiceImpl` 的**方法体**（现成的 CRUD 实现） | Mapper 继承 `BaseMapper` 的**方法签名**（声明，无实现） |
| 实现由谁提供 | 你自己 + 继承的父类 | **MyBatis 运行时动态代理** |
| 接口的作用 | 对外契约：Controller 拿着用，方便替换/mock/代理 | 给 MyBatis 的作业清单：照着方法名生成 SQL |
| 能不能换成类 | 能（但失去替换性和测试便利） | 不能（JDK 动态代理只认接口，且根本没有实现可写） |

## 一句话总结

> **Service 层是"契约 + 真实现"，所以有类；Mapper 层是"清单 + 框架代写实现"，所以只有接口。** 前者用类继承白拿现成方法体（`ServiceImpl`），后者用接口继承白拿方法签名（`BaseMapper`），再由 MyBatis 生成代理把实现补上。两者都是"继承"——只是一个继承代码，一个继承声明，这正是你观察到的两处继承的本质差异。