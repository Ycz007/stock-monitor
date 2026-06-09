package com.stockmonitor.smsys.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TSecurityNews;

/**
 * 证券快讯查询服务接口
 */
public interface SecurityNewsService {

    /**
     * 分页查询证券快讯，按创建时间倒序
     */
    Page<TSecurityNews> page(int pageNum, int pageSize);

    /**
     * 标记已读
     */
    boolean markRead(Long id);

    /**
     * 根据ID查询快讯详情
     */
    TSecurityNews getById(Long id);
}
