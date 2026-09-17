package org.example.zhiku.mq.consumer;


import org.example.zhiku.DTO.DocMsgDTO;
import org.example.zhiku.service.DocService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DocumentConsumer {
    @Autowired
    private DocService docService;
    @RabbitListener(queues = "${zhiku.rabbitmq.document-queue-name}")
    public void receive(DocMsgDTO message){
        Boolean flag = docService.ToChunkService(message);
    }
}
