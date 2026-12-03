package org.example.zhiku.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.example.zhiku.DTO.MsgDTO;
import org.example.zhiku.VO.MsgVO;
import org.example.zhiku.common.result.Result;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.example.zhiku.service.MsgService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class MsgController {
    @Autowired
    private MsgService msgService;
    @GetMapping("/MsgList/{convId}")
    public ResponseEntity<Result<List<MsgVO>>> MsgList(@PathVariable Long convId, HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(msgService.msgListService(userId, convId)));
    }
    @PostMapping("/chat/{convId}")
    public ResponseEntity<Result<String>> chat(@PathVariable Long convId, @Valid @RequestBody MsgDTO msgDTO, HttpServletRequest request){
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(msgService.chatService(userId, convId, msgDTO)));
    }
}
