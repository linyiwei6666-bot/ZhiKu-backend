package org.example.zhiku.common.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
public class ChunkMsgDTO {
    private Long documentId;
    private Long kBaseId;
    private Integer chunkIndex;
    private String content;
}
