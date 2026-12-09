package org.example.zhiku.VO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.example.zhiku.common.entity.Message;

import java.util.List;

@Data   // 自动生成 Getter/Setter, toString, equals, hashCode
@AllArgsConstructor  //生成全参构造函数
@NoArgsConstructor   //无参构造函数
@Builder  //开启 Builder（建造者）模式 的链式调用赋值方式。
public class MsgVO {
    private Long id;
    private Long conversationId;
    private String role;
    private String content;
    private List<Message.RefChunk> referenceChunks;
}
