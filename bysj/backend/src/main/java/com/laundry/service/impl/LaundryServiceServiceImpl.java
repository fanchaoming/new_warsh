package com.laundry.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;//redis新增
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.laundry.entity.LaundryService;
import com.laundry.mapper.LaundryServiceMapper;
import com.laundry.service.LaundryServiceService;
import org.springframework.cache.annotation.Cacheable;//redis新增
import org.springframework.stereotype.Service;

import java.util.List;//redis新增
//我是一个编程痴狂者，为了掌握技术我应
@Service
public class LaundryServiceServiceImpl extends ServiceImpl<LaundryServiceMapper, LaundryService> implements LaundryServiceService {

    /**
     * @Cacheable 的执行流程（Cache Aside 模式）：
     * 1. 先查缓存：key = services::all  →  命中：直接返回，不执行方法体
     * 2. 未命中：执行方法体查数据库 → 返回值自动写入缓存 → 返回
     *
     * cacheNames = "services"  →  缓存区名字，Redis 里的 key 是 services::all
     * key = "'all'"            →  固定 key（listAll 没有参数，所有人查的都是同一份列表）
     *                             注意引号不能省：key 里写的是字符串字面量，不是 SpEL 表达式
     */
    @Override
    @Cacheable(cacheNames = "services", key = "'all'")//
    public List<LaundryService> listAll() {
        return list(new LambdaQueryWrapper<LaundryService>().orderByAsc(LaundryService::getId));
    }
}
//为什么是 Service 而不是 Controller？
// 两个理由：
//  1. 分层：Controller 只管"收请求、发响应"，不管"数据从哪来"。缓存是数据访问层的职责——所以 @Cacheable 跟着查询逻辑走，查询在哪，注解在哪。
//  2. 复用：如果listAll()被多个Controller调用（比如管理员接口、用户接口都查服务列表），缓存只在Service加一次，所有入口都生效。放在Controller
//  就得每个入口各加一遍，漏一个就脏一次。
//  怎么用：固定五步
//  // 第 1 步：import（IntelliJ 里 Alt+Enter 自动导）
//  import org.springframework.cache.annotation.Cacheable;
//  // 第 2 步：确认这是个"读方法"（返回要缓存的数据）
//  // 第 3 步：方法声明为 public（代理只能拦 public 方法）
//  // 第 4 步：方法正上方写注解，想好两个参数：
//  //         cacheNames = "名字"      缓存区，一个业务一块
//  //         key = "'常量'"          无参数方法用常量（引号必须）
//  //         key = "#参数名"          有参数方法用参数（后面教）
//  // 第 5 步：写方法体（就是普通查询，不用管缓存）
//  public List<LaundryService> listAll() {
//      return list(...);
//  }
//  三个经典坑（别人都栽过）
//  坑 1：注解放在私有方法上 → 启动就报错。代理拦不住 private 方法，所以必须 public。
//  坑 2：同类内部自己调用自己 → 缓存不生效。比如 Service 里另一个方法内部 this.listAll()，绕过了代理，注解白写。这是最隐蔽的坑。
//  坑 3：key 忘了引号 → key = "all" 会报 SpEL 表达式错误（找不到变量 all）。常量字符串必须加单引号：key = "'all'"。
