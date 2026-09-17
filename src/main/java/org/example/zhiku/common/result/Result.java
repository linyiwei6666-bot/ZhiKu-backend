package org.example.zhiku.common.result;

import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;

    // 原错误代码：private T date;
    // 为什么改：date 是日期的英文单词，接口统一返回体这里实际表示业务数据，应命名为 data。
    // 改完后：前端统一从 response.data.data 读取业务数据，语义也与常见 REST 返回结构一致。
    public static <T> Result<T> success(T data){
        return Result.<T>builder()
                .code(200)
                .message("成功")
                .data(data)
                .build();
    }

    public static Result<?> fail(int code, String message){
        return Result.builder()
                .code(code)
                .message(message)
                .build();
    }
}
