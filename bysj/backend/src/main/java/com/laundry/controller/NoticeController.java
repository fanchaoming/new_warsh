package com.laundry.controller;

import com.laundry.common.ApiResponse;
import com.laundry.entity.Notice;
import com.laundry.security.UserContext;
import com.laundry.service.NoticeService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }
//查公告列表
    @GetMapping
    public ApiResponse<List<Notice>> list() {
        return ApiResponse.success(noticeService.listPublished());
    }
//详情信息
    @GetMapping("/{id}")
    @Cacheable(cacheNames="Notices",key="#id")
    public ApiResponse<?> detail(@PathVariable Long id) {
        Notice notice = noticeService.getById(id);
        if (notice == null) {
            return ApiResponse.fail("公告不存在");
        }
        return ApiResponse.success(notice);
    }
//那我有带你疑惑就是为什么我查询的时候他就知道在缓存里找到正确答案，
//新增公告
    @PostMapping
    @CacheEvict(cacheNames="Notices",allEntries=true)
    public ApiResponse<?> create(@RequestBody Notice notice) {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可操作");
        }
        return ApiResponse.success("新增成功", noticeService.create(notice));
    }
//更新公告
    @PutMapping("/{id}")
    @CacheEvict(cacheNames="Notices",allEntries=true)
    public ApiResponse<?> update(@PathVariable Long id, @RequestBody Notice notice) {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可操作");
        }
        return ApiResponse.success("修改成功", noticeService.update(id, notice));
    }
//删除公告
    @DeleteMapping("/{id}")
    @CacheEvict(cacheNames="Notices",allEntries=true)
    public ApiResponse<Void> delete(@PathVariable Long id) {
        if (!UserContext.isAdmin()) {
            return ApiResponse.forbidden("仅管理员可操作");
        }
        noticeService.removeById(id);
        return ApiResponse.success("删除成功", null);
    }

}
