package org.example.zhiku.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
@TableName("operation_log")
public class OperationLog {

    /**
     * 日志ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 操作用户ID
     */
    private Long userId;

    /**
     * 操作用户名
     */
    private String username;

    /**
     * 操作类型
     * 例如：新增、修改、删除、查询、登录、退出登录
     */
    private String operation;

    /**
     * 请求方法
     * 例如：POST、DELETE、GET
     */
    private String requestMethod;

    /**
     * 请求URL
     */
    private String requestUrl;

    /**
     * Java方法
     * 例如：KnowledgeBaseService.delete
     */
    private String method;

    /**
     * 请求参数
     */
    private String requestParam;

    /**
     * 操作结果
     * SUCCESS / FAIL
     */
    private String result;

    /**
     * 异常信息
     */
    private String errorMessage;

    /**
     * 执行耗时，单位：ms
     */
    private Long costTime;

    /**
     * 客户端IP
     */
    private String ip;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}