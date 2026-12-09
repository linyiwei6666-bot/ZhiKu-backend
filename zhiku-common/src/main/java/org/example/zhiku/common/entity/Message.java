package org.example.zhiku.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
@TableName(value = "message", autoResultMap = true)  //告诉MyBatis-Plus根据实体类上的@TableField(typeHandler=...)配置，自动帮我生成一份resultMap"
public class Message {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private String role;
    private String content;

    @TableField(typeHandler = JacksonTypeHandler.class) //用JacksonTypeHandler 进行序列化和反序列化
    private List<RefChunk> referenceChunks;

    private Integer promptTokens;
    private Integer completionTokens;
    private LocalDateTime createdAt;

    //因jackson没法序列化localdateTime, 所以创建了一个去掉时间的DocChunk
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Builder
    public static class RefChunk{
        private Long id;
        private Long documentId;
        private Integer chunkIndex;
        private String content;
        private String vectorId;
    }

}
