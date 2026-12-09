package org.example.zhiku.worker.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;

@Configuration
public class RabbitMQConfig {
    @Value("${zhiku.rabbitmq.document-exchange-name}")
    private String DOCUMENT_EXCHANGE_NAME;
    @Value("${zhiku.rabbitmq.chunk-exchange-name}")
    private String CHUCK_EXCHANGE_NAME;
    @Value("${zhiku.rabbitmq.delete-exchange-name}")
    private String DELETE_EXCHANGE_NAME;
    @Value("${zhiku.rabbitmq.document-queue-name}")
    private String DOCUMENT_QUEUE_NAME;
    @Value("${zhiku.rabbitmq.chunk-queue-name}")
    private String CHUCK_QUEUE_NAME;
    @Value("${zhiku.rabbitmq.delete-queue-name}")
    private String DELETE_QUEUE_NAME;
    @Value("${zhiku.rabbitmq.document-dlx-name}")
    private String DOCUMENT_DLX_NAME;
    @Value("${zhiku.rabbitmq.chunk-dlx-name}")
    private String CHUNK_DLX_NAME;
    @Value("${zhiku.rabbitmq.delete-dlx-name}")
    private String DELETE_DLX_NAME;
    @Value("${zhiku.rabbitmq.document-dlq-name}")
    private String DOCUMENT_DLQ_NAME;
    @Value("${zhiku.rabbitmq.chunk-dlq-name}")
    private String CHUNK_DLQ_NAME;
    @Value("${zhiku.rabbitmq.delete-dlq-name}")
    private String DELETE_DLQ_NAME;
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
    声明delete交换机
    参数：名称，是否持久化， 是否自动删除
     */
    @Bean
    public FanoutExchange deleteExchange(){
        return new FanoutExchange(DELETE_EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange documentDeadExchange() {
        return new DirectExchange(DOCUMENT_DLX_NAME, true, false);
    }

    @Bean
    public DirectExchange chunkDeadExchange() {
        return new DirectExchange(CHUNK_DLX_NAME, true, false);
    }

    @Bean
    public DirectExchange deleteDeadExchange() {
        return new DirectExchange(DELETE_DLX_NAME, true, false);
    }

    /*
    声明document队列（失败超限后进入死信队列）
    */
    @Bean
    public Queue documentQueue() {
        return QueueBuilder.durable(DOCUMENT_QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DOCUMENT_DLX_NAME)
                .withArgument("x-dead-letter-routing-key", DOCUMENT_DLQ_NAME)
                .build();
    }
    /*
    声明chunk队列
    */
    @Bean
    public Queue chunkQueue() {
        return QueueBuilder.durable(CHUCK_QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", CHUNK_DLX_NAME)
                .withArgument("x-dead-letter-routing-key", CHUNK_DLQ_NAME)
                .build();
    }
    /*
    声明delete队列
    */
    @Bean
    public Queue deleteQueue() {
        return QueueBuilder.durable(DELETE_QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DELETE_DLX_NAME)
                .withArgument("x-dead-letter-routing-key", DELETE_DLQ_NAME)
                .build();
    }

    @Bean
    public Queue documentDeadQueue() {
        return QueueBuilder.durable(DOCUMENT_DLQ_NAME).build();
    }

    @Bean
    public Queue chunkDeadQueue() {
        return QueueBuilder.durable(CHUNK_DLQ_NAME).build();
    }

    @Bean
    public Queue deleteDeadQueue() {
        return QueueBuilder.durable(DELETE_DLQ_NAME).build();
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
    @Bean
    public Binding deleteQueueBinding(Queue deleteQueue, FanoutExchange deleteExchange){
        return BindingBuilder.bind(deleteQueue).to(deleteExchange);
    }

    @Bean
    public Binding documentDeadQueueBinding(Queue documentDeadQueue, DirectExchange documentDeadExchange) {
        return BindingBuilder.bind(documentDeadQueue).to(documentDeadExchange).with(DOCUMENT_DLQ_NAME);
    }

    @Bean
    public Binding chunkDeadQueueBinding(Queue chunkDeadQueue, DirectExchange chunkDeadExchange) {
        return BindingBuilder.bind(chunkDeadQueue).to(chunkDeadExchange).with(CHUNK_DLQ_NAME);
    }

    @Bean
    public Binding deleteDeadQueueBinding(Queue deleteDeadQueue, DirectExchange deleteDeadExchange) {
        return BindingBuilder.bind(deleteDeadQueue).to(deleteDeadExchange).with(DELETE_DLQ_NAME);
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
        template.setMandatory(true);
        return template;
    }
}
