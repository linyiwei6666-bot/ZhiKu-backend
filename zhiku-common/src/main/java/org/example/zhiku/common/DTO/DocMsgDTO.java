package org.example.zhiku.common.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class DocMsgDTO {
    private Long eventId;
    private String eventType;
    private Long documentId;
    private Long kBaseId;
    private String fileType;
    private String filePath;

    // 原错误代码：
    // private DocumentReader reader;
    // private Path path;
    // 为什么改：RabbitMQ 消息应该只包含可序列化、可跨进程传输的数据，不能把 Java Lambda/接口实现和 Path 对象塞进消息。
    // 改完后：RabbitMQ 中传递的是 documentId、知识库 ID、文件类型、文件路径，消费者可以独立处理消息。
}
