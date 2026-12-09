package org.example.zhiku.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
public class KBaseDTO {
    private Long userId;

    @NotBlank(message = "知识库名称不能为空")
    @Size(max = 40, message = "知识库名称不能超过 40 个字符")
    private String name;

    @Size(max = 200, message = "描述不能超过 200 个字符")
    private String description;
}
