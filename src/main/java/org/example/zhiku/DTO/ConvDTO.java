package org.example.zhiku.DTO;


import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
public class ConvDTO {
    @NotNull(message = "请选择知识库")
    private Long knowledgeBaseId;

    @Size(max = 60, message = "会话名称不能超过 60 个字符")
    private String title;
}
