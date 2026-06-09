package com.stockmonitor.smsys.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.stockmonitor.smsys.entity.TSecurityNews;
import com.stockmonitor.smsys.mapper.TSecurityNewsMapper;
import com.stockmonitor.smsys.service.SecurityNewsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SecurityNewsServiceImpl implements SecurityNewsService {

    private final TSecurityNewsMapper securityNewsMapper;

    @Override
    public Page<TSecurityNews> page(int pageNum, int pageSize) {
        Page<TSecurityNews> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TSecurityNews> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(TSecurityNews::getCreateTime);
        return securityNewsMapper.selectPage(page, wrapper);
    }

    @Override
    public boolean markRead(Long id) {
        TSecurityNews news = securityNewsMapper.selectById(id);
        return news != null;
    }

    @Override
    public TSecurityNews getById(Long id) {
        return securityNewsMapper.selectById(id);
    }
}
