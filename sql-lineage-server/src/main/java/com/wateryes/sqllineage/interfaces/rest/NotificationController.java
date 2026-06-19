package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.notification.NotificationApplicationService;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.dto.NotificationVO;
import com.wateryes.sqllineage.interfaces.rest.dto.UnreadCountVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统通知控制器
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    @Autowired
    private NotificationApplicationService notificationApplicationService;

    /**
     * 分页查询通知列表
     */
    @GetMapping
    public Result<List<NotificationVO>> listNotifications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Boolean unreadOnly) {
        boolean onlyUnread = Boolean.TRUE.equals(unreadOnly);
        return Result.success(notificationApplicationService.listNotifications(page, size, onlyUnread));
    }

    /**
     * 获取未读通知数量
     */
    @GetMapping("/unread-count")
    public Result<UnreadCountVO> getUnreadCount() {
        return Result.success(notificationApplicationService.countUnread());
    }

    /**
     * 标记单条通知已读
     */
    @PutMapping("/{id}/read")
    public Result<String> markRead(@PathVariable Long id) {
        if (!notificationApplicationService.markRead(id)) {
            return Result.notFound("通知不存在: " + id);
        }
        return Result.success("已标记为已读");
    }

    /**
     * 标记全部通知已读
     */
    @PutMapping("/read-all")
    public Result<String> markAllRead() {
        notificationApplicationService.markAllRead();
        return Result.success("已全部标记为已读");
    }
}
