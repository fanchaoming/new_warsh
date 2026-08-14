package com.laundry.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.laundry.entity.LaundryService;

public interface LaundryServiceService extends IService<LaundryService> {
    // 查询全部服务（按 id 升序），带缓存
    java.util.List<LaundryService> listAll();//redis新增
}
