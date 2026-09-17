package org.example.zhiku.service.Impl;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import org.example.zhiku.DTO.ChunkMsgDTO;
import org.example.zhiku.DTO.MsgDTO;
import org.example.zhiku.VO.MsgVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.dao.ConvMapper;
import org.example.zhiku.dao.DocChunkMapper;
import org.example.zhiku.dao.KBaseMapper;
import org.example.zhiku.dao.MsgMapper;
import org.example.zhiku.entity.DocumentChunk;
import org.example.zhiku.entity.Message;
import org.example.zhiku.service.MsgService;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MsgServiceImpl implements MsgService {
    @Autowired
    private MsgMapper msgMapper;
    @Autowired
    private DocChunkMapper docChunkMapper;
    @Autowired
    private ConvMapper convMapper;
    @Autowired
    private KBaseMapper kBaseMapper;

    private final VectorStore vectorStore;
    //spring AI 只提供ChatClient.Builder这个bean, 没有提供ChatClient实例
    private final ChatClient chatClient;
    public MsgServiceImpl(VectorStore vectorStore, ChatClient.Builder chatClientBuilder) {
        this.vectorStore = vectorStore;
        this.chatClient = chatClientBuilder.build();
    }
    @Override
    public List<MsgVO> msgListService(Long userId, Long convId) {
        if (convMapper.selectByUserIdAndId(userId, convId) == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
        }
        return msgMapper.selectByAndConvId(convId).stream().map(msg ->{
            MsgVO vo = new MsgVO();
            BeanUtils.copyProperties(msg, vo);
            return vo;
        }).toList();
    }

    @Override
    public String chatService(Long userId, Long convId, MsgDTO msgDTO) {
        if (convMapper.selectByUserIdAndId(userId, convId) == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
        }
        if (kBaseMapper.selectByIdAndUserId(msgDTO.getKBaseId(), userId) == null){
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        creUserMsgService(convId, msgDTO);
        //问题转换成向量并且搜索
        List<Document> documents = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(msgDTO.getText())
                        .filterExpression(String.format("kBaseId == '%d'", msgDTO.getKBaseId()))
                        .topK(5)
                        .build()
        );
        //内容拼接
        String context = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));
        //拼接提问文本
        String prompt = """
        你是一个知识库问答助手。
        
        请根据下面的知识库内容回答用户问题。
        
        【知识库内容】
        %s
        
        【用户问题】
        %s
        
        要求：
        1. 优先根据知识库内容回答
        2. 不要编造知识库中不存在的信息
        3. 如果知识库中没有相关内容，请明确告诉用户
        """.formatted(context, msgDTO.getText());
        ChatResponse result =  chatClient
                .prompt() //开启一次新的请求构建
                .user(prompt) //设置这次请求里的 user 消息
                .call() //发起同步调用
                .chatResponse();
        if (result == null){
            throw new BusinessException(ErrorCode.DEEPSEEK_ERROR);
        }
        creAssistantMsgService(convId, msgDTO, documents, result);
        return result.getResult().getOutput().getText();
    }

    @Override
    public Boolean creAssistantMsgService(Long convId, MsgDTO msgDTOm, List<Document> documents, ChatResponse result) {
        List<Message.RefChunk> list = documents.stream().map(doc ->{
            Map<String, Object> Metadata = doc.getMetadata();
            DocumentChunk docChunk =  docChunkMapper.selectByVectorId((String)Metadata.get("vectorId"));
            Message.RefChunk refChunk = new Message.RefChunk();
            BeanUtils.copyProperties(docChunk, refChunk);
            return refChunk;
        }).toList();
        Message message = Message.builder()
                .conversationId(convId)
                .role("assistant")
                .content(result.getResult().getOutput().getText())
                .referenceChunks(list)
                .promptTokens(result.getMetadata().getUsage().getPromptTokens())
                .completionTokens(result.getMetadata().getUsage().getCompletionTokens())
                .createdAt(LocalDateTime.now())
                .build();
        msgMapper.insert(message);
        return true;
    }

    @Override
    public Boolean creUserMsgService(Long convId, MsgDTO msgDTO) {
        Message message = Message.builder()
                .conversationId(convId)
                .role("user")
                .content(msgDTO.getText())
                .createdAt(LocalDateTime.now())
                .build();
        msgMapper.insert(message);
        return true;
    }
}
