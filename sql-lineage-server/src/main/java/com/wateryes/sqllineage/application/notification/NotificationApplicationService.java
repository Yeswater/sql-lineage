package com.wateryes.sqllineage.application.notification;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SystemNotificationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.SystemNotificationMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.NotificationVO;
import com.wateryes.sqllineage.interfaces.rest.dto.UnreadCountVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统通知应用服务（数据库持久化）
 */
@Service
public class NotificationApplicationService {

    @Autowired
    private SystemNotificationMapper notificationMapper;

    /**
     * 分页查询通知列表
     *
     * @param page       页码（从 1 开始）
     * @param size       每页条数
     * @param unreadOnly 是否仅未读
     * @return 通知 VO 列表
     */
    public List<NotificationVO> listNotifications(int page, int size, boolean unreadOnly) {
        Page<SystemNotificationEntity> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<SystemNotificationEntity> wrapper = new LambdaQueryWrapper<SystemNotificationEntity>()
                .eq(unreadOnly, SystemNotificationEntity::getIsRead, false)
                .orderByDesc(SystemNotificationEntity::getCreatedAt);
        IPage<SystemNotificationEntity> result = notificationMapper.selectPage(pageParam, wrapper);
        return result.getRecords().stream().map(this::toVo).collect(Collectors.toList());
    }

    /**
     * 统计未读通知数量
     *
     * @return 未读数量 VO
     */
    public UnreadCountVO countUnread() {
        long count = notificationMapper.selectCount(new LambdaQueryWrapper<SystemNotificationEntity>()
                .eq(SystemNotificationEntity::getIsRead, false));
        return UnreadCountVO.builder().count(count).build();
    }

    /**
     * 标记单条通知已读
     *
     * @param id 通知 ID
     * @return 是否成功
     */
    @Transactional
    public boolean markRead(Long id) {
        SystemNotificationEntity entity = notificationMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsRead(true);
        notificationMapper.updateById(entity);
        return true;
    }

    /**
     * 标记全部通知已读
     */
    @Transactional
    public void markAllRead() {
        notificationMapper.update(null, new LambdaUpdateWrapper<SystemNotificationEntity>()
                .set(SystemNotificationEntity::getIsRead, true)
                .eq(SystemNotificationEntity::getIsRead, false));
    }

    /**
     * 创建系统通知（供业务模块调用）
     *
     * @param type    通知类型
     * @param title   标题
     * @param content 内容
     * @return 持久化后的实体
     */
    @Transactional
    public SystemNotificationEntity createNotification(String type, String title, String content) {
        SystemNotificationEntity entity = SystemNotificationEntity.builder()
                .type(type)
                .title(title)
                .content(content)
                .isRead(false)
                .build();
        notificationMapper.insert(entity);
        return entity;
    }

    private NotificationVO toVo(SystemNotificationEntity entity) {
        return NotificationVO.builder()
                .id(entity.getId())
                .type(entity.getType())
                .title(entity.getTitle())
                .content(entity.getContent())
                .isRead(Boolean.TRUE.equals(entity.getIsRead()))
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .build();
    }
}
