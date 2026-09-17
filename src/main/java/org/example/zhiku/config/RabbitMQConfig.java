package org.example.zhiku.config;

import com.rabbitmq.client.AMQP;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;

import org.springframework.amqp.core.Queue;
@Configuration
public class RabbitMQConfig {
    @Value("${zhiku.rabbitmq.document-exchange-name}")
    private String DOCUMENT_EXCHANGE_NAME;
    @Value("${zhiku.rabbitmq.chunk-exchange-name}")
    private String CHUCK_EXCHANGE_NAME;
    @Value("${zhiku.rabbitmq.document-queue-name}")
    private String DOCUMENT_QUEUE_NAME;
    @Value("${zhiku.rabbitmq.chunk-queue-name}")
    private String CHUCK_QUEUE_NAME;
    /*
    声明document交换机
    参数：名称，是否持久化， 是否自动删除
     */
    @Bean
    public FanoutExchange documentExchange(){
        return new FanoutExchange(DOCUMENT_EXCHANGE_NAME, true, false);
    }
    /*
    声明chunk交换机
    参数：名称，是否持久化， 是否自动删除
     */
    @Bean
    public FanoutExchange chunkExchange(){
        return new FanoutExchange(CHUCK_EXCHANGE_NAME, true, false);
    }
    /*
    声明document队列
    参数：名称，是否持久化，是否是独占的，是否自动删除
     */
    @Bean
    public Queue documentQueue() {
        return new Queue(DOCUMENT_QUEUE_NAME, true, false, false);
    }
    /*
    声明document队列
    参数：名称，是否持久化，是否是独占的，是否自动删除
     */
    @Bean
    public Queue chunkQueue() {
        return new Queue(CHUCK_QUEUE_NAME, true, false, false);
    }
    /*
    声明绑定关系
     */
    @Bean
    public Binding documentQueueBinding(Queue documentQueue, FanoutExchange documentExchange){
        return BindingBuilder.bind(documentQueue).to(documentExchange);
    }
    @Bean
    public Binding chunkQueueBinding(Queue chunkQueue, FanoutExchange chunkExchange){
        return BindingBuilder.bind(chunkQueue).to(chunkExchange);
    }
    /*
    统一使用 JSON 消息转换器
    */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    /*
    生产者发送消息用的 RabbitTemplate，指定使用 JSON 转换器
    */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}
