package com.campusbook.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campusbook.entity.AuditLog;

public interface AuditLogService {
    void log(Long operatorId, String action, String targetType, Long targetId, String detail, String ip);
    IPage<AuditLog> getLogs(int page, int pageSize, String action, String targetType);
}
