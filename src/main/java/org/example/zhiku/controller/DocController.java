package org.example.zhiku.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.example.zhiku.VO.ReadDocVO;
import org.example.zhiku.aop.Log;
import org.example.zhiku.common.result.Result;
import org.example.zhiku.interceptor.JwtInterceptor;
import org.example.zhiku.service.DocService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
public class DocController {
    @Autowired
    private DocService docService;

    @GetMapping("/ReadDocList/{kBaseId}")
    public ResponseEntity<Result<List<ReadDocVO>>> ReadDocList(@PathVariable Long kBaseId, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(docService.ReadDocService(userId, kBaseId)));
    }

    @Log("上传文档")
    @PostMapping("/CreDocument/{kBaseId}")
    public ResponseEntity<Result<Boolean>> CreDocument(
            @PathVariable Long kBaseId,
            @RequestParam("file") MultipartFile multipartFile,
            HttpServletRequest request) {
        // 原错误代码：@PostMapping("/CreDocument/{userId}/{kBaseId}")，并从 PathVariable 接收 userId。
        // 为什么改：客户端传来的 userId 可以被随意篡改，不能作为权限依据。
        // 改完后：接口 URL 不再携带 userId，当前用户由 JWT 决定。
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(docService.CreDocService(userId, kBaseId, multipartFile)));
    }

    @Log("删除文档")
    @DeleteMapping("/DelDocument/{id}")
    public ResponseEntity<Result<Boolean>> DelDocument(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(JwtInterceptor.USER_ID_ATTRIBUTE);
        return ResponseEntity.ok(Result.success(docService.DelDocService(userId, id)));
    }
}
