先把你真正想弄清的东西钉死：**你要问的是两件事，但其实是一件事的两面**——

> A. `updateById`、`save` 这些方法是从哪"变"出来的，为什么实现类对象直接就能用？
> B. 为什么每个 Service 都要写成"接口 + 继承 `ServiceImpl<M, T>`"这个固定套路？

答案：**B 这个套路的存在意义，就是为了让 A 成立。** 泛型里传的 M（mapper）和 T（实体），正是那些"现成方法"能知道"去操作哪张表"的配置信息。

## 一、方法不是"变"出来的，是继承来的

你看到的 `save`、`updateById`、`getById`、`list`……**没有一个是你自己写的**，也不在你自己的 Service 接口里。它们全部定义在 MyBatis-Plus 的两个类里：

```
IService<T>（接口）            ← 声明了 save/updateById/getById/list... 十几个方法
ServiceImpl<M, T>（实现类）     ← 把 IService 里每个方法都实现了一遍
```

而你的实现类是：

```java
public class LaundryOrderServiceImpl
        extends ServiceImpl<LaundryOrderMapper, LaundryOrder>
```

**`extends` 就意味着继承**：父类 `ServiceImpl` 里所有写好的方法，子类直接拥有。所以你 `ServiceImpl` 内部写 `this.save(...)`、`this.updateById(...)` 时，用的是从父类"继承"来的方法——和你自己定义的方法调用起来没区别。这就是"实现类对象可以直接用"的全部秘密，**没有任何魔法，就是普通的 Java 继承**。

## 二、那泛型传 M 和 T 干嘛？——给继承来的方法"配参数"

光继承还不够：`save` 方法签名是 `save(T entity)`，如果 T 不知道是 `LaundryOrder`，这个方法就没法知道要往哪张表插、有哪些列。

所以 `ServiceImpl<M, T>` 的两个泛型参数，就是给所有继承来的方法用的"配置"：

| 泛型 | 传的是什么 | 它让继承的方法知道了什么 |
| --- | --- | --- |
| `T` | 实体类 `LaundryOrder` | **哪张表**：读 `@TableName("\`order\`")` → 表名是 order；读 `@TableField("user_id")` → 知道 userId 对应哪列；知道主键是哪个字段 |
| `M` | Mapper 接口 `LaundryOrderMapper` | **用哪个 mapper**：父类里有个 `baseMapper` 字段（类型就是 M），`save` 实现是 `return baseMapper.insert(entity)`，`updateById` 实现是 `return baseMapper.updateById(entity)` |

泛型不是"随便传的摆设"——Java 类的泛型实参会被写进编译后的 class 文件（Signature 属性），运行时能被反射读出来。MyBatis-Plus 启动时正是靠反射读出 `T = LaundryOrder`，照着实体的注解把 `SELECT / INSERT / UPDATE / DELETE` 全套 SQL 自动生成好（比如 `updateById` → `UPDATE \`order\` SET user_id=?, status=?... WHERE id=?`）；Spring 靠反射把 `M = LaundryOrderMapper` 具体化，把这个 Mapper 的代理对象注入到 `baseMapper` 字段。

所以链路是：

```
你调 this.updateById(order)
  → 继承自 ServiceImpl 的方法体：baseMapper.updateById(order)   ← M 决定用哪个 mapper
  → MyBatis 查注册表："LaundryOrderMapper.updateById" 对应的 SQL  ← T 决定是哪张表的 SQL
  → 执行 SQL，结果映射回 LaundryOrder
```

## 三、和你发现的规律逐条对上

你观察到的每个现象，现在都能解释：

| 你发现的规律 | 为什么必须这样 |
| --- | --- |
| "Service 层一个接口一个实现类" | Controller 只依赖接口（面向接口编程），Spring 按接口类型注入实现类的 Bean。接口是"引用类型"，实际拿到的对象是 `LaundryOrderServiceImpl`，接口本身从不被实例化 |
| "实现类继承 `ServiceImpl<>`" | 就是靠这行继承，白拿到全套 CRUD 方法，不然每个业务都要自己重写 insert/select/update |
| "泛型传一个 mapper 接口过去" | 让父类知道 `baseMapper` 具体是哪个——注入哪一个 Mapper 代理 |
| "还会传一个对应操作的实体类" | 让父类知道操作哪张表、有哪些列——决定生成的 SQL 长什么样 |
| "实例化对应接口" | 这里的"实例化"其实是**依赖注入**：Spring 把实现类 Bean 赋给接口类型的引用；Mapper 接口则是 MyBatis 造的**动态代理对象**，也不是"接口被实例化" |

## 一句话总结

> 你能直接 `this.save(...)`、`this.updateById(...)`，是因为这些方法是父类 `ServiceImpl<M, T>` **继承**给你的；而泛型 M、T 就是这套继承机制的"接线口"——**M 告诉它用哪个 Mapper，T 告诉它操作哪张表**。你发现的固定套路，就是 MyBatis-Plus 为了让你"一行代码继承到全套 CRUD"而设计的标准骨架。

所以你的两个问题本质是同一个：**A（方法哪来的）的答案就是 B（为什么都长这样）**。理解到"继承 + 泛型当配置"这两点，这套代码就不再是死记的模板，而是能自己推理的结构了。