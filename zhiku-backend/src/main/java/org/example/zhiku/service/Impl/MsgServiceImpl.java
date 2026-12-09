package org.example.zhiku.service.Impl;

import org.example.zhiku.DTO.MsgDTO;
import org.example.zhiku.VO.MsgVO;
import org.example.zhiku.common.enums.ErrorCode;
import org.example.zhiku.common.exception.BusinessException;
import org.example.zhiku.common.dao.ConvMapper;
import org.example.zhiku.common.dao.DocChunkMapper;
import org.example.zhiku.common.dao.KBaseMapper;
import org.example.zhiku.common.dao.MsgMapper;
import org.example.zhiku.common.entity.Conversation;
import org.example.zhiku.common.entity.DocumentChunk;
import org.example.zhiku.common.entity.Message;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class MsgServiceImpl implements MsgService {
    private static final int HISTORY_LIMIT = 10;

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
        Conversation conversation = convMapper.selectByUserIdAndId(userId, convId);
        if (conversation == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_ACCESS_DENIED);
        }
        if (!Objects.equals(conversation.getKnowledgeBaseId(), msgDTO.getKBaseId())) {
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        if (kBaseMapper.selectByIdAndUserId(msgDTO.getKBaseId(), userId) == null){
            throw new BusinessException(ErrorCode.KNOWLEDGE_BASE_ACCESS_DENIED);
        }
        creUserMsgService(convId, msgDTO);
        String history = buildHistoryPrompt(convId);
        //问题转换成向量并且搜索
        List<Document> documents = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(msgDTO.getText())
                        .filterExpression(String.format("kBaseId == '%d'", msgDTO.getKBaseId()))
                        .topK(5)
                        .build()
        );
        if (documents == null) {
            documents = List.of();
        }
        //内容拼接
        String context = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));
        //拼接提问文本
        String prompt = """
        你是一个知识库问答助手。
        
        请根据下面的知识库内容和历史对话回答用户问题。
        
        【历史对话】
        %s
        
        【知识库内容】
        %s
        
        【用户问题】
        %s
        
        要求：
        1. 优先根据知识库内容回答
        2. 不要编造知识库中不存在的信息
        3. 如果知识库中没有相关内容，请明确告诉用户
        4. 可结合历史对话保持上下文连贯
        """.formatted(history.isBlank() ? "（暂无历史对话）" : history, context, msgDTO.getText());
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
        List<Message.RefChunk> list = new ArrayList<>();
        if (documents != null) {
            for (Document doc : documents) {
                list.add(toRefChunk(doc));
            }
        }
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

    private String buildHistoryPrompt(Long convId) {
        List<Message> history = msgMapper.selectByAndConvId(convId);
        if (history == null || history.size() <= 1) {
            return "";
        }
        int end = history.size() - 1;
        int start = Math.max(0, end - HISTORY_LIMIT);
        return history.subList(start, end).stream()
                .map(msg -> (msg.getRole() == null ? "unknown" : msg.getRole()) + ": " + Objects.toString(msg.getContent(), ""))
                .collect(Collectors.joining("\n"));
    }

    private Message.RefChunk toRefChunk(Document doc) {
        Message.RefChunk refChunk = new Message.RefChunk();
        Map<String, Object> metadata = doc.getMetadata();
        String vectorId = metadata == null ? null : asString(metadata.get("vectorId"));
        if (vectorId != null) {
            DocumentChunk docChunk = docChunkMapper.selectByVectorId(vectorId);
            if (docChunk != null) {
                BeanUtils.copyProperties(docChunk, refChunk);
                return refChunk;
            }
        }
        if (metadata != null) {
            refChunk.setVectorId(vectorId);
            refChunk.setDocumentId(asLong(metadata.get("documentId")));
            refChunk.setChunkIndex(asInteger(metadata.get("chunkIndex")));
        }
        refChunk.setContent(doc.getText());
        return refChunk;
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer asInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
