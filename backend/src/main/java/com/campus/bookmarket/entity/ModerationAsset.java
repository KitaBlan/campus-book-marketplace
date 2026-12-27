package com.campus.bookmarket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("moderation_asset")
public class ModerationAsset {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String scene;

    private String url;

    /** 对象存储 key，注销时据此删除文件 */
    private String objectKey;

    private String sha256;

    private Long size;

    private String contentType;

    private String status;

    private String reason;

    private Long reviewedBy;

    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;
}
