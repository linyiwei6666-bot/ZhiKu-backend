package org.example.zhiku.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
public class MsgDTO {
    @NotNull(message = "请选择知识库")
    private Long KBaseId;

    @NotBlank(message = "消息内容不能为空")
    private String text;
}
