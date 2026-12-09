package org.example.zhiku.common.enums;

import lombok.*;

@Getter
@AllArgsConstructor  //生成全参构造函数
public enum ErrorCode {
    //未知错误
    ERROR(500,"失败"),
    RUNTIME_ERROR(900,"运行时异常"),
    DATAACCESS_ERROR(901, "数据库异常"),

    // 通用错误 10000-19999
    PARAM_ERROR(10001, "参数错误"),
    UNAUTHORIZED(10002, "未授权访问"),
    INVALID(10003, "授权无效"),
    DIR_CRE_ERROR(10004,"文件夹创建失败"),
    MQ_MESSAGE_SEND_FAILED(10005, "MQ消息发送失败"),
    MINIO_OPEN_ERROR(10006, "MinIO文件打开失败"),
    MINIO_UPLOAD_ERROR(10007, "MinIO文件写入失败"),
    MINIO_DELETE_ERROR(10008, "MinIO文件删除失败"),
    MINIO_BUCKET_CREATE_ERROR(10008, "MinIO桶创建失败"),
    STORAGE_FILE_NOT_FOUND(10009, "存储中的文件不存在"),

    // 用户模块 20000-29999
    USER_NOT_FOUND(20001, "用户不存在或密码错误"),
    USER_ALREADY_EXISTS(20002, "用户已存在"),
    Email_ALREADY_REGISTER(20003, "邮箱已使用"),
    REGISTER_AGAIN_ERROR(20004, "两次密码输入不一致"),

    // 文档模块 30000-39999
    DOCUMENT_NOT_FOUND(30001, "文档不存在"),
    DOCUMENT_PARSE_FAILED(30002, "文档解析失败"),
    DOCUMENT_TYPE_ERROR(30003, "文件类型错误"),
    DOCUMENT_SERVE_FAILED(30004, "文件保存失败"),
    DOCUMENT_READ_FAILED(30005, "文档读取失败"),
    DOCUMENT_IS_EMPTY(30006, "文档为空"),
    DOCUMENT_ACCESS_DENIED(30007, "无法访问该文档"),
    DOCUMENT_DELETE_FAILED(30008, "文件删除失败"),
    DOCUMENT_TOO_LARGE(30009, "文件大小超过限制"),

    // 知识库模块 40000-49999
    KNOWLEDGE_BASE_NOT_FOUND(40001, "知识库不存在"),
    KNOWLEDGE_BASE_ACCESS_DENIED(40002, "无权访问该知识库"),
    KNOWLEDGE_BASE_ALREADY_EXISTS(40003, "知识库已存在"),
    KNOWLEDGE_BASE_IS_DELETING(40004, "知识库正在删除"),

    //聊天模块 50000-59999
    CONVERSATION_ACCESS_DENIED(50001, "无权访问该聊天"),
    DEEPSEEK_ERROR(50002, "deepseek调用失败");

    private final int code;
    private final String message;

}
