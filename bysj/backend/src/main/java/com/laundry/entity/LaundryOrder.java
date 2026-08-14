package com.laundry.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("`order`")
public class LaundryOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("user_id")
    private Long userId;
    @TableField("service_id")
    private Long serviceId;
    private String status;
    @TableField("total_price")
    private BigDecimal totalPrice;
    @TableField("create_time")
    private LocalDateTime createTime;
    @TableField("update_time")
    private LocalDateTime updateTime;
//    private Long id;#
//    private Long userId;#
//    private String username;
//    private String phone;
//    private Long serviceId;#
//    private String serviceName;
//    private String serviceDescription;//服务描述
//    private String status;//状态#
//    private BigDecimal totalPrice;//总价#
//    private LocalDateTime createTime;//创建时间#
//    private LocalDateTime updateTime;#

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getServiceId() { return serviceId; }
    public void setServiceId(Long serviceId) { this.serviceId = serviceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public void setTotalPrice(BigDecimal totalPrice) { this.totalPrice = totalPrice; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
//好问题，这其实不是"反了"，而是你理解漏了一个关键点：**实体类只映射"一张表"，回复类映射的是"多张表联查出来的结果"**。
//
//## 核心原因：字段来自别的表
//
//`LaundryOrder` 只对应 `laundry_order` 这一张表，它只包含订单本身的列：
//
//```
//id, order_no, user_id, service_id, status, amount, create_time ...
//```
//
//而 `OrderDetailResponse` 里的 `username`、`phone` 来自**用户表**，`serviceName`、
// `serviceDescription` 来自**服务项目表**。订单表里只有 `user_id` 和 `service_id` 这两个外键，没有这些冗余字段。
//
//所以详情页要显示"下单人手机号、服务名称"时，光查订单表是拿不到的，必须做联表查询：
//
//```sql
//SELECT o.*, u.username, u.phone, s.name AS service_name, s.description AS service_description
//FROM laundry_order o
//LEFT JOIN user u ON o.user_id = u.id
//LEFT JOIN service s ON o.service_id = s.id
//WHERE o.id = ?
//```
//
//这个查询结果横跨三张表，没有哪张表能单独当它的"实体"，所以它只能落到 DTO 里——就是 `OrderDetailResponse`。
//
//## 两种方向都存在，各有各的原因
//
//你说的"回复类比实体少字段"（隐藏 password、deleted 等敏感字段）确实是对的，但那是**过滤方向**；现在是**聚合方向**：
//
//| 方向                         | 原因                               | 例子                   |
//|---                          |---                                 |  ---                  |
//| Response 比 Entity **少**字段 | 隐藏敏感/内部字段（密码、逻辑删除标记） | 用户信息里不返回 password |
//| Response 比 Entity **多**字段 | 联表聚合，字段来自多张表               | 订单详情里带用户名、服务名 |
//
//同一套规则可以同时出现，不矛盾。
//
//## 这个 JOIN 在哪里写的？
//
//这就是我之前说"只有特别复杂的 SQL 才需要自己写"的那个场景。MyBatis-Plus 自动生成的 `selectById`、`save` 都是**单表**操作，
// 填不了联查字段，所以通常两种做法：
//
//1. **Mapper 接口里写 `@Select` 注解或 XML**，结果直接映射到 `OrderDetailResponse`
//2. 或者在 Service 里查订单 + 查用户 + 查服务，手动 `set` 拼装
//
//你去看下 `OrderMapper`（或对应的 XML），大概率能找到一条带 JOIN 的查询。
//
//## 顺带一个知识点
//如果你想把这些字段硬塞进实体类（不推荐），必须加 `@TableField(exist = false)` 告诉 MyBatis-Plus"这列表里没有"，
// 否则自动 SQL 会把它当成表列去查，直接报错。这也是"实体=表结构"的佐证——加个表里没有的字段都会出问题。
//
//一句话总结：**实体类是"单表快照"，回复类可以是"多表视图"**。OrderDetailResponse 多的那几个字段来自用户表和服务表，
// 靠 JOIN 查询填充，所以它比 LaundryOrder 字段多很正常，这正是 DTO 存在意义的一部分。