package com.laundry.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.laundry.entity.Notice;
import com.laundry.mapper.NoticeMapper;
import com.laundry.service.NoticeService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NoticeServiceImpl extends ServiceImpl<NoticeMapper, Notice> implements NoticeService {
//展示公告列表
    @Override
    @Cacheable(cacheNames="Notices",key="'all'")//参数cacheNames是可以随便取的，但是要见名知义，key是不能随便写的，我暂时就知道一个"'all'"，还有一个"#id"
    public List<Notice> listPublished() {
        return list(new LambdaQueryWrapper<Notice>().orderByDesc(Notice::getPublishTime));
    }//return的这个list()继承自MyBatis-Plus的serviceImpl，等价于this.baseMapper.selectList(wrapper)



//### 一、基本用法
//
//    // 创建 Notice 实体的查询包装器
//    LambdaQueryWrapper<Notice> wrapper = new LambdaQueryWrapper<>();
// 添加条件：相当于 WHERE notice_title = 'xxx' AND status = 1
//    wrapper.eq(Notice::getNoticeTitle, "系统公告")
//           .eq(Notice::getStatus, 1)
//           .orderByDesc(Notice::getCreateTime);  // 按创建时间倒序
//    // 执行查询
//    List<Notice> list = noticeMapper.selectList(wrapper);
//
//### 二、常用条件方法
//
//            | 方法                        |  SQL 示例     | 说明 |
//            |------                       |----------   |------|
//            | `eq(Notice::getStatus, 1)` | `status = 1` | 等于 |
//            | `ne(Notice::getType, 0)` | `type <> 0` | 不等于 |
//            | `gt(Notice::getAge, 18)` | `age > 18` | 大于 |
//            | `ge(Notice::getAge, 18)` | `age >= 18` | 大于等于 |
//            | `lt(Notice::getAge, 60)` | `age < 60` | 小于 |
//            | `le(Notice::getAge, 60)` | `age <= 60` | 小于等于 |
//            | `like(Notice::getTitle, "关键词")` | `title LIKE '%关键词%'` | 模糊匹配 |
//            | `in(Notice::getId, ids)` | `id IN (1,2,3)` | 包含 |
//            | `orderByAsc(Notice::getCreateTime)` | `ORDER BY create_time ASC` | 升序 |
//            | `orderByDesc(Notice::getCreateTime)` | `ORDER BY create_time DESC` | 降序 |
//            | `isNull(Notice::getRemark)` | `remark IS NULL` | 为空 |
//            | `between(Notice::getTime, start, end)` | `time BETWEEN ? AND ?` | 区间 |
//
//### 三、动态条件拼接
//
//    LambdaQueryWrapper<Notice> wrapper = new LambdaQueryWrapper<>();
//    wrapper.eq(Notice::getStatus, 1);   // 必查条件
//    根据传入参数动态判断是否添加条件
//    if (StringUtils.hasText(title)) {
//        wrapper.like(Notice::getNoticeTitle, title);
//    }
//    if (type != null) {
//        wrapper.eq(Notice::getNoticeType, type);
//    }
//### 四、常用查询方法调用
//
//    // 查询一条
//    Notice notice = noticeMapper.selectOne(wrapper);
//    // 查询列表
//    List<Notice> list = noticeMapper.selectList(wrapper);
//    // 查询数量
//    Long count = noticeMapper.selectCount(wrapper);
//    // 查询是否存在
//    boolean exists = noticeMapper.exists(wrapper);
//    // 分页查询
//    Page<Notice> page = new Page<>(1, 10);   // 第1页，每页10条
//    Page<Notice> result = noticeMapper.selectPage(page, wrapper);


//新建公告

    @Override
    public Notice create(Notice notice) {
        LocalDateTime now = LocalDateTime.now();
        if (notice.getPublishTime() == null) {
            notice.setPublishTime(now);
        }
        notice.setCreateTime(now);
        notice.setUpdateTime(now);
        save(notice);
        return notice;
    }
//更新公告
    @Override
    public Notice update(Long id, Notice notice) {
        Notice existed = getById(id);
        if (existed == null) {
            throw new RuntimeException("公告不存在");
        }
        existed.setTitle(notice.getTitle());
        existed.setType(notice.getType());
        existed.setSummary(notice.getSummary());
        existed.setContent(notice.getContent());
        existed.setPublishTime(notice.getPublishTime() == null ? existed.getPublishTime() : notice.getPublishTime());
        existed.setUpdateTime(LocalDateTime.now());
        updateById(existed);
        return existed;
    }
}
