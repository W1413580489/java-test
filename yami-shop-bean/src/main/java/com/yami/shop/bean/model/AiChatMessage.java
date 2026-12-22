package com.yami.shop.bean.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * 图文语音多模态智能客服问答记录实体
 */
@Data
@TableName("tz_ai_chat_message")
public class AiChatMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long msgId;

    private String sessionId;

    private String userId;

    /** user / assistant */
    private String role;

    /** text / image / voice / multimodal */
    private String msgType;

    private String content;

    private String imageUrl;

    private String audioUrl;

    private String recommendedProdIds;

    private Date createTime;
}
