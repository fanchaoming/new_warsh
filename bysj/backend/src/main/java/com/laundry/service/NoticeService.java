package com.laundry.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.laundry.entity.Notice;

import java.util.List;

public interface NoticeService extends IService<Notice> {
    List<Notice> listPublished();
    Notice create(Notice notice);
    Notice update(Long id, Notice notice);
}
