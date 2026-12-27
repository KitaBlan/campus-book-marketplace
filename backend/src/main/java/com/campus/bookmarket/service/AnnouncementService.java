package com.campus.bookmarket.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.bookmarket.common.BusinessException;
import com.campus.bookmarket.dto.AnnouncementRequest;
import com.campus.bookmarket.entity.Announcement;
import com.campus.bookmarket.mapper.AnnouncementMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementMapper announcementMapper;

    public List<Announcement> publicList(String type) {
        LambdaQueryWrapper<Announcement> qw = new LambdaQueryWrapper<Announcement>()
                .eq(Announcement::getStatus, 1)
                .le(Announcement::getPublishTime, LocalDateTime.now())
                .orderByDesc(Announcement::getPublishTime);
        if (StringUtils.hasText(type)) {
            qw.eq(Announcement::getType, type);
        }
        return announcementMapper.selectList(qw.last("LIMIT 20"));
    }

    public List<Announcement> adminList() {
        return announcementMapper.selectList(new LambdaQueryWrapper<Announcement>()
                .orderByDesc(Announcement::getCreatedAt));
    }

    public void save(AnnouncementRequest req) {
        Announcement announcement = new Announcement();
        announcement.setTitle(req.getTitle());
        announcement.setContent(req.getContent());
        announcement.setType(req.getType());
        announcement.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        announcement.setPublishTime(LocalDateTime.now());
        announcementMapper.insert(announcement);
    }

    public void update(Long id, AnnouncementRequest req) {
        Announcement announcement = announcementMapper.selectById(id);
        if (announcement == null) {
            throw new BusinessException(404, "公告不存在");
        }
        announcement.setTitle(req.getTitle());
        announcement.setContent(req.getContent());
        announcement.setType(req.getType());
        if (req.getStatus() != null) {
            announcement.setStatus(req.getStatus());
        }
        announcementMapper.updateById(announcement);
    }

    public void delete(Long id) {
        announcementMapper.deleteById(id);
    }
}
