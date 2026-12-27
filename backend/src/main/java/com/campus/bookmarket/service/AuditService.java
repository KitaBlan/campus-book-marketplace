package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.bookmarket.common.PageResult;
import com.campus.bookmarket.entity.AuditLog;
import com.campus.bookmarket.mapper.AuditLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;

    public void log(Long adminId, String action, String targetType, Long targetId, String detail, String ip) {
        insert(adminId, "admin", action, targetType, targetId, detail, ip);
    }

    public void logUser(Long userId, String action, String targetType, Long targetId, String detail, String ip) {
        insert(userId, "user", action, targetType, targetId, detail, ip);
    }

    private void insert(Long actorId, String actorType, String action, String targetType,
                        Long targetId, String detail, String ip) {
        AuditLog log = new AuditLog();
        log.setAdminId(actorId);
        log.setActorType(actorType);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        log.setIp(ip);
        auditLogMapper.insert(log);
    }

    public PageResult<AuditLog> page(int page, int size, String action) {
        LambdaQueryWrapper<AuditLog> qw = new LambdaQueryWrapper<AuditLog>()
                .orderByDesc(AuditLog::getCreatedAt);
        if (StringUtils.hasText(action)) {
            qw.eq(AuditLog::getAction, action);
        }
        Page<AuditLog> p = auditLogMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(p.getRecords(), p.getTotal(), page, size);
    }
}
