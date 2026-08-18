package com.laundry.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.laundry.common.ApiResponse;
import com.laundry.entity.LaundryService;
import com.laundry.security.UserContext;
import com.laundry.service.LaundryServiceService;
import org.springframework.cache.annotation.CacheEvict;//redis新增
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final LaundryServiceService laundryServiceService;

    public ServiceController(LaundryServiceService laundryServiceService) {
        this.laundryServiceService = laundryServiceService;
    }

    @GetMapping
    public ApiResponse<List<LaundryService>> listServices() {
//        List<LaundryService> list = laundryServiceService.list(new LambdaQueryWrapper<LaundryService>().orderByAsc(LaundryService::getId));
        // 查询逻辑已下沉到 Service（listAll 带 @Cacheable），Controller 不关心数据从哪来
        List<LaundryService> list = laundryServiceService.listAll();//redis新增
        return ApiResponse.success(list);
    }

    // @CacheEvict：写完数据后把 services 缓存区整个清掉，保证下次查询读到的是新数据//redis新增
    // allEntries = true 表示清空该缓存区的全部 key（服务列表只有一条缓存，全清最省事）//redis新增
    @PostMapping
//    如果这里没有加缓存，新增服务后不会清空缓存，查询依旧是在缓存内查询，
    @CacheEvict(cacheNames = "services", allEntries = true)//redis新增
    public ApiResponse<?> createService(@RequestBody LaundryService service) {
        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可操作");
        laundryServiceService.save(service);
        return ApiResponse.success("新增成功", service);
    }

    @PutMapping("/{id}")
    @CacheEvict(cacheNames = "services", allEntries = true)//redis新增
    public ApiResponse<?> updateService(@PathVariable Long id, @RequestBody LaundryService service) {
        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可操作");
        service.setId(id);
        laundryServiceService.updateById(service);
        return ApiResponse.success("修改成功", service);
    }

    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames = "services", allEntries = true)//redis新增
    public ApiResponse<Void> deleteService(@PathVariable Long id) {
        if (!UserContext.isAdmin()) return ApiResponse.forbidden("仅管理员可操作");
        laundryServiceService.removeById(id);
        return ApiResponse.success("删除成功", null);
    }

}
